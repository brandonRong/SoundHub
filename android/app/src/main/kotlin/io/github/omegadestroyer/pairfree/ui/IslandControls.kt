// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.omegadestroyer.pairfree.R
import io.github.omegadestroyer.pairfree.bluetooth.Paired
import io.github.omegadestroyer.pairfree.island.FeedbackActivity
import io.github.omegadestroyer.pairfree.island.IslandArt
import io.github.omegadestroyer.pairfree.island.IslandModels
import io.github.omegadestroyer.pairfree.island.MediaActivity
import io.github.omegadestroyer.pairfree.island.MediaOutput
import io.github.omegadestroyer.pairfree.ui.theme.Look
import kotlinx.coroutines.delay

/** The system player remains usable while the vendor channel opens, or if it fails. */
@Composable
internal fun IslandControls(device: Paired, slot: Int) {
    val context = LocalContext.current
    key(slot) {
        AndroidView(factory = { IslandArt(it, slot) }, modifier = Modifier.fillMaxWidth().height(132.dp))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppButton(if (IslandModels.isAirPods(slot)) "媒体与电量" else "媒体控制", {
            MediaActivity.open(context, slot, device.address)
        }, Modifier.weight(1f))
        AppButton("切换输出", { MediaOutput.choose(context) }, Modifier.weight(1f))
    }
}

@Composable
internal fun ConnectionFeedback() {
    val context = LocalContext.current
    AppButton("查看连接日志", {
        context.startActivity(Intent(context, FeedbackActivity::class.java))
    }, Modifier.fillMaxWidth())
}

@Composable
internal fun WaitingForBattery(device: Paired, slot: Int, otherData: Boolean) {
    var waiting by remember(device.address) { mutableStateOf(true) }
    LaunchedEffect(device.address) {
        delay(8_000)
        waiting = false
    }
    if (waiting) Label(stringResource(R.string.reading))
    else Panel {
        val message = when {
            IslandModels.isAirPods(slot) -> "还没收到分耳电量。点「媒体与电量」可尝试开盖估算。"
            otherData -> "已收到设备数据，暂未读到电量。"
            else -> "控制通道已打开，尚未读到设备数据。请退出原厂应用后重连。媒体控制仍可单独使用。"
        }
        Text(message, style = Look.type.small, color = Look.colors.secondaryText)
        if (!otherData) ConnectionFeedback()
    }
}
