package com.dailyflow.domain

import com.dailyflow.domain.model.RepeatDays
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek

class RepeatDaysTest {
    @Test fun `none encodes to zero`() = assertEquals(0, RepeatDays.None.toMask())

    @Test fun `every day encodes to 127`() = assertEquals(127, RepeatDays.EveryDay.toMask())

    @Test fun `monday is bit 0 and sunday is bit 6`() {
        assertEquals(1, RepeatDays(setOf(DayOfWeek.MONDAY)).toMask())
        assertEquals(64, RepeatDays(setOf(DayOfWeek.SUNDAY)).toMask())
    }

    @Test fun `mask round trips for every possible value`() {
        for (mask in 0..127) assertEquals(mask, RepeatDays.fromMask(mask).toMask())
    }

    @Test fun `weekdays decode correctly`() {
        val weekdays = RepeatDays.fromMask(0b0011111)
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY), weekdays.days)
    }
}
