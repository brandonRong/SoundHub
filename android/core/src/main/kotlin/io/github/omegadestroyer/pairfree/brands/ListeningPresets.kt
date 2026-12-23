// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.brands

import io.github.omegadestroyer.pairfree.protocol.bose.BoseSession
import io.github.omegadestroyer.pairfree.protocol.sony.SonyCommand
import io.github.omegadestroyer.pairfree.protocol.sony.SonyModels
import io.github.omegadestroyer.pairfree.protocol.sony.SonyNoise
import io.github.omegadestroyer.pairfree.protocol.sony.SonyOut
import io.github.omegadestroyer.pairfree.protocol.sony.SonySession

/** Manual scenes. The noise fields come from the actual response layout, never the model name alone. */
enum class SonyScene { FOCUS, SPEECH, AMBIENT, WIND }

internal fun SonySession.scenePacket(scene: SonyScene): SonyOut? {
    val name = model?.name ?: return null
    if (name != "WH-1000XM3" && name != "WF-1000XM3") return null
    val reported = modelName
    if (reported != null && SonyModels.fromName(reported)?.name != name) return null
    val n = noise ?: return null
    if (n.tableSet != tableSet || n.mode == null || !n.hasNoiseCancelling || !n.hasAmbient) return null
    return when (scene) {
        SonyScene.FOCUS -> n.set(mode = SonyNoise.Mode.NOISE_CANCELLING, wind = n.wind?.let { false })
        SonyScene.WIND -> n.set(mode = SonyNoise.Mode.NOISE_CANCELLING, wind = true)
        SonyScene.SPEECH -> n.set(mode = SonyNoise.Mode.AMBIENT, level = 15, voice = true)
        SonyScene.AMBIENT -> n.set(mode = SonyNoise.Mode.AMBIENT, level = 12, voice = false)
    }
}

fun SonySession.scenes(): List<SonyScene> = SonyScene.entries.filter { scenePacket(it) != null }

fun SonySession.matchesScene(scene: SonyScene): Boolean {
    val n = noise ?: return false
    val target = n.after(scenePacket(scene) ?: return false)
    return n.mode == target.mode && n.voice == target.voice && n.wind == target.wind && n.level == target.level
}

internal fun SonySession.sceneRead(): SonyOut? =
    noise?.let { SonyOut.table1(SonyCommand.Set1.NCASM_GET_PARAM, it.type) }

/** The QC Earbuds II slot accepts three device levels. Other Bose models keep the standard UI. */
data class BoseTone(val bass: Int, val middle: Int, val treble: Int) {
    val levels get() = listOf(bass, middle, treble)
}

fun BoseSession.currentTone(): BoseTone? {
    if (productId != 0x4064) return null
    val values = threeBandTone() ?: return null
    return BoseTone(values[0], values[1], values[2])
}
