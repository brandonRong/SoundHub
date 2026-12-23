// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.omegadestroyer.pairfree.AppViewModel
import io.github.omegadestroyer.pairfree.bluetooth.Brand
import io.github.omegadestroyer.pairfree.bluetooth.LinkStatus
import io.github.omegadestroyer.pairfree.bluetooth.Paired
import io.github.omegadestroyer.pairfree.brands.*
import io.github.omegadestroyer.pairfree.eq.BandEqTarget
import io.github.omegadestroyer.pairfree.eq.EqState
import io.github.omegadestroyer.pairfree.island.IslandLog
import io.github.omegadestroyer.pairfree.island.IslandModels
import io.github.omegadestroyer.pairfree.protocol.huawei.HuaweiTalk
import io.github.omegadestroyer.pairfree.ui.theme.Look
import kotlinx.coroutines.delay

internal class ListeningChoice(val name: String, val selected: Boolean, val apply: () -> Boolean)
internal class ListeningOptions(val title: String, val detail: String, val choices: List<ListeningChoice>)

/** Only a live driver can supply shortcuts. Guard taps across device changes and reconnects. */
internal fun AppViewModel.listeningOptions(device: Paired, eq: EqState?): ListeningOptions? {
    val channel = connection.status.value as? LinkStatus.Connected ?: return null
    if (channel.device != device) return null
    val driver = connection.driver ?: return null
    fun unchanged() = connection.status.value === channel && connection.driver === driver
    return when (driver) {
        is SonyDriver -> {
            val session = driver.session ?: return null
            val scenes = session.scenes()
            val choices = scenes.map { scene ->
                val title = when (scene) {
                    SonyScene.FOCUS -> "专注降噪"
                    SonyScene.SPEECH -> "交谈"
                    SonyScene.AMBIENT -> "环境声"
                    SonyScene.WIND -> "减风噪"
                }
                ListeningChoice(title, session.matchesScene(scene)) {
                    unchanged() && driver.session === session && driver.applyScene(scene)
                }
            }
            val detail = if (SonyScene.SPEECH in scenes) "交谈开启人声聚焦，环境声为 15 档。环境声模式使用 12 档，关闭人声聚焦。" else "使用耳机支持的降噪模式。"
            ListeningOptions("手动场景", detail, choices)
        }
        is BoseDriver -> {
            val session = driver.session ?: return null
            val current = session.currentTone() ?: return null
            val choices = listOf(
                "均衡" to BoseTone(0, 0, 0), "人声" to BoseTone(-2, 2, 1),
                "低音" to BoseTone(3, 0, 0), "明亮" to BoseTone(0, 0, 2),
            ).mapNotNull { (title, tone) ->
                if (session.tonePackets(tone.levels) == null) return@mapNotNull null
                ListeningChoice(title, current == tone) {
                    unchanged() && driver.session === session && driver.applyTone(current, tone)
                }
            }
            ListeningOptions("三段调音", "低音 ${current.bass}  ·  中音 ${current.middle}  ·  高音 ${current.treble}", choices)
        }
        else -> {
            if (device.brand != Brand.HUAWEI || device.model != "FreeClip 2" || eq == null) return null
            val source = (eq.target as? BandEqTarget)?.source as? HuaweiTalk ?: return null
            val names = mapOf("Default" to "默认", "Bass boost" to "低音增强", "Treble boost" to "高音增强", "Voices" to "人声")
            val choices = eq.profiles.mapNotNull { profile ->
                val name = profile.preset?.name ?: return@mapNotNull null
                val title = names[name] ?: return@mapNotNull null
                if (name !in source.eqPresetNames) return@mapNotNull null
                ListeningChoice(title, source.eqReport?.preset == name) {
                    if (!unchanged() || equalizer.openFor != device.address || equalizer.state.value !== eq ||
                        (driver.eqSource(device, null)?.target as? BandEqTarget)?.source !== source ||
                        name !in source.eqPresetNames) false
                    else {
                        val frames = source.eqPresetFrames(name)
                        if (frames.isNullOrEmpty()) false
                        else {
                            // A quick choice waits for the real EQ report. The driver schedules a read-back.
                            driver.sendEq(frames)
                            true
                        }
                    }
                }
            }
            ListeningOptions("快捷音效", "可用音效随耳机返回的选项变化。", choices)
        }
    }.takeIf { it.choices.size >= 2 }
}

@Composable
internal fun ListeningPanel(device: Paired, options: ListeningOptions) {
    val context = LocalContext.current
    val current = options.choices.singleOrNull { it.selected }?.name
    var pending by remember(device.address) { mutableStateOf<String?>(null) }
    var error by remember(device.address) { mutableStateOf<String?>(null) }
    LaunchedEffect(current) { error = null }
    val slot = IslandModels.identify(device.name)
    // Queueing a request is not confirmation. Match the requested name against incoming reports.
    LaunchedEffect(pending, current == pending) {
        val wanted = pending ?: return@LaunchedEffect
        if (wanted != current) {
            delay(8500)
            error = "尚未读到目标设置，请检查设备或重新连接。"
            IslandLog.record(context, slot, IslandLog.Event.PRESET_TIMEOUT)
        } else {
            IslandLog.record(context, slot, IslandLog.Event.PRESET_MATCH)
        }
        pending = null
    }
    Panel {
        Text(options.title, style = Look.type.heading)
        Text(error ?: pending?.let { "已请求「$it」，等待更新…" } ?: options.detail,
            style = Look.type.small, color = if (error == null) Look.colors.secondaryText else Look.colors.destructive)
        for (pair in options.choices.chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in pair) {
                    AppButton(if (option.selected) "✓  " + option.name else option.name, {
                        if (pending == null && !option.selected) {
                            val sent = option.apply()
                            IslandLog.record(context, slot, if (sent) IslandLog.Event.PRESET else IslandLog.Event.PRESET_UNAVAILABLE)
                            error = if (sent) null else "设备状态已变化，请重新选择。"
                            if (sent) pending = option.name
                        }
                    }, Modifier.weight(1f), primary = option.selected, enabled = pending == null)
                }
            }
        }
    }
}
