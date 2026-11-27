package com.dailyflow.domain.model

import java.time.DayOfWeek

/**
 * Weekdays on which a routine repeats. The routine form requires at least one day; an empty set is representable but is never due on any day.
 * Stored in Room as a bitmask (bit 0 = Monday ... bit 6 = Sunday) — see [toMask]/[fromMask].
 */
@JvmInline
value class RepeatDays(val days: Set<DayOfWeek>) {

    fun toMask(): Int = days.fold(0) { acc, d -> acc or (1 shl (d.value - 1)) }

    operator fun contains(day: DayOfWeek) = day in days

    companion object {
        val None = RepeatDays(emptySet())
        val EveryDay = RepeatDays(DayOfWeek.entries.toSet())

        fun fromMask(mask: Int): RepeatDays =
            RepeatDays(DayOfWeek.entries.filterTo(mutableSetOf()) { mask and (1 shl (it.value - 1)) != 0 })
    }
}
