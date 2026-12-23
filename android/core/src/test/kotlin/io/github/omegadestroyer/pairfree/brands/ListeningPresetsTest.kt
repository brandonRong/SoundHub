// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.brands

import io.github.omegadestroyer.pairfree.protocol.bose.*
import io.github.omegadestroyer.pairfree.protocol.sony.*
import io.github.omegadestroyer.pairfree.protocol.huawei.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ListeningPresetsTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }
    private fun SonySession.reply(vararg data: Int) = receive(SonyMessage(SonyWire.TABLE1, 0, bytes(*data)))

    @Test fun whXm3SpeechIsOneSetAndDoesNotFalselyChangeTheDisplayedMode() {
        val s = SonySession(1, SonyModels.of("WH-1000XM3"))
        assertTrue(s.scenes().isEmpty())
        s.reply(0x67, 2, 1, 2, 2, 1, 0, 14)
        assertTrue(s.matchesScene(SonyScene.FOCUS))
        assertEquals(SonyOut.table1(0x68, 2, 0x11, 2, 0, 1, 1, 15), s.scenePacket(SonyScene.SPEECH))
        assertEquals(SonyOut.table1(0x66, 2), s.sceneRead())
        assertFalse(s.matchesScene(SonyScene.SPEECH))
        s.reply(0x69, 2, 1, 2, 0, 1, 1, 15)
        assertTrue(s.matchesScene(SonyScene.SPEECH))
        assertEquals(SonyOut.table1(0x68, 2, 0x11, 2, 1, 1, 1, 15), s.scenePacket(SonyScene.WIND))
    }

    @Test fun wfXm3UsesTheReportedLayoutAndSuppressesUnsupportedModes() {
        val s = SonySession(2, SonyModels.of("WF-1000XM3"))
        s.reply(0x67, 0x17, 1, 1, 0, 0, 10)
        assertEquals(SonyOut.table1(0x68, 0x17, 1, 1, 1, 1, 15), s.scenePacket(SonyScene.SPEECH))
        assertEquals(SonyOut.table1(0x68, 0x17, 1, 1, 1, 0, 12), s.scenePacket(SonyScene.AMBIENT))
        assertNull(s.scenePacket(SonyScene.WIND))
        s.reply(0x67, 0x11, 1, 1, 1, 0, 0)
        assertNull(s.scenePacket(SonyScene.SPEECH))
        val different = "WH-1000XM4".map { it.code }
        s.reply(SonyCommand.Set1.CONNECT_RET_DEVICE_INFO, 1, different.size, *different.toIntArray())
        assertTrue(s.scenes().isEmpty())
    }

    @Test fun boseValidatesEveryBandBeforeSendingAndLeavesVolumeAlone() {
        val s = BoseSession()
        val band = BoseFunction.SETTINGS_RANGE_CONTROL
        val packet = bytes(-10,10,1,2, -10,10,0,0, -5,5,3,1)
        s.receive(BosePacket(band, BoseOperator.STATUS, packet))
        assertNull(s.currentTone())
        s.receive(BosePacket(BoseFunction.PRODUCT_INFO_PRODUCT_ID_VARIANTS, BoseOperator.STATUS, bytes(0x40,0x64,0)))
        assertEquals(BoseTone(0,3,1), s.currentTone())
        assertNull(s.tonePackets(listOf(-2, 6, 1)))
        assertTrue(s.tonePackets(listOf(0,3,1))!!.isEmpty())
        assertEquals(listOf(BosePacket.setGet(band,254,0), BosePacket.setGet(band,2,1)), s.tonePackets(listOf(-2,2,1)))
        assertEquals(BoseTone(0,3,1), s.currentTone())
        s.receive(BosePacket(band, BoseOperator.STATUS, packet + byteArrayOf(0)))
        assertNull(s.currentTone())
        s.receive(BosePacket(band, BoseOperator.STATUS, packet.copyOf().apply { this[3]=0 }))
        assertNull(s.currentTone())
    }

    @Test fun freeClipUsesOnlyReportedPresetsAndReadsBack() {
        val clip = HuaweiTalk(HuaweiModels.of("FreeClip 2")!!)
        assertTrue(clip.eqPresetNames.isEmpty())
        clip.feed(HuaweiPacket(0x2b,0x4a, listOf(HuaweiTlv(2, bytes(1)), HuaweiTlv(3, bytes(1,9)))).bytes())
        assertEquals(setOf("Default", "Voices"), clip.eqPresetNames.toSet())
        assertNull(clip.eqPresetFrames("Treble boost"))
        val out = HuaweiParser().feed(clip.eqPresetFrames("Voices")!!.single()).single()
        assertTrue(clip.isEqWrite(out))
        assertEquals(0x49, out.command)
        assertArrayEquals(byteArrayOf(9), out.fields.single().value)
        assertEquals("Default", clip.eqReport?.preset)
        assertTrue(clip.eqReadBack().any { it.command == 0x4a })
    }
}
