// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island

import io.github.omegadestroyer.pairfree.protocol.Command
import io.github.omegadestroyer.pairfree.protocol.EarbudState
import io.github.omegadestroyer.pairfree.protocol.Value
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ShelfPowerTest {
    @Test fun noStaleBatteryAndNoOtherAddressOrSlot() {
        val meter = ShelfPower()
        val state = EarbudState(mapOf(
            Command.BATTERY_LEFT to Value.Number(55),
            Command.BATTERY_CASE to Value.Number(0),
            Command.BATTERY_RIGHT to Value.Number(99),
        ))
        meter.record(7, "one", state, 1_000L)
        assertTrue(meter.read(7,"one",2_000L)!!.label.startsWith("左55%  右99%  盒0%"))
        assertNull(meter.read(7,"two",2_000L))
        assertNull(meter.read(2,"one",2_000L))
        assertNull(meter.read(7,"one",999L))
        meter.record(7, "one", state, 1_800_000L)
        assertEquals(1L, meter.read(7,"one",1_800_999L)!!.remainingMs)
        assertNull(meter.read(7,"one",1_801_000L))
        assertTrue(meter.record(7,"one",state,1_801_000L, newConnection = true))
        assertEquals(1_800_000L, meter.read(7,"one",1_801_000L)!!.remainingMs)
    }
    @Test fun headphonesAreNotALeftEarbud() {
        val meter = ShelfPower()
        meter.record(1, "one", EarbudState(mapOf(Command.BATTERY_LEFT to Value.Number(100))), 1L)
        assertTrue(meter.read(1, "one", 3L)!!.label.startsWith("电量 100%"))
        meter.record(7, "other", EarbudState(mapOf(Command.BATTERY_LEFT to Value.Number(255))), 1L)
        assertNull(meter.read(7,"other",2L))
    }
}
