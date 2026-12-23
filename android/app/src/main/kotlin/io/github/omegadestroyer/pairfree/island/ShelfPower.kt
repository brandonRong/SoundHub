// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island

import io.github.omegadestroyer.pairfree.protocol.Command
import io.github.omegadestroyer.pairfree.protocol.EarbudState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Main-thread only. A tiny, process-local history of actual headset replies, never of BLE estimates. */
internal class ShelfPower {
    private data class Record(val address: String, val value: String, val timestamp: Long)
    private val latest = arrayOfNulls<Record>(IslandModels.COUNT)
    private val time = DateTimeFormatter.ofPattern("HH:mm")
    var onChanged: (() -> Unit)? = null

    class Reading(val label: String, val remainingMs: Long)

    fun read(slot: Int, address: String, now: Long): Reading? {
        val record = latest.getOrNull(slot) ?: return null
        val age = now - record.timestamp
        if (record.address != address || age !in 0L until 1_800_000L) return null
        val clock = time.format(Instant.ofEpochMilli(record.timestamp).atZone(ZoneId.systemDefault()))
        return Reading(record.value + "  ·  " + clock, 1_800_000L - age)
    }

    /** True when a fresh reading was stored. Other settings changing must not reset its age. */
    fun record(slot: Int, address: String, state: EarbudState, now: Long, newConnection: Boolean = false): Boolean {
        if (slot !in latest.indices || slot == IslandModels.GO || slot == IslandModels.ACTON) return false
        fun percent(command: Command) = state.battery(command)?.takeIf { it.isPercent }?.percent?.takeIf { it in 0..100 }
        val left = percent(Command.BATTERY_LEFT)
        val right = percent(Command.BATTERY_RIGHT)
        val box = percent(Command.BATTERY_CASE)
        val both = state.supports(Command.BATTERY_RIGHT)
        val level = listOfNotNull(
            left?.let { (if (both) "左" else "电量 ") + it + "%" },
            right?.let { "右$it%" },
            box?.let { "盒$it%" },
        ).joinToString("  ")
        if (level.isEmpty()) return false
        val previous = latest[slot]
        if (!newConnection && previous?.address == address && previous.value == level) return false
        latest[slot] = Record(address, level, now)
        onChanged?.invoke()
        return true
    }
}
