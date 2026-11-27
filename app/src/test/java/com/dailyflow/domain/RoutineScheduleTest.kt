package com.dailyflow.domain

import com.dailyflow.domain.model.RepeatDays
import com.dailyflow.domain.schedule.RoutineSchedule
import com.dailyflow.testing.at
import com.dailyflow.testing.routine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** 2026-11-26 is a Thursday. */
class RoutineScheduleTest {
    private val utc: ZoneId = ZoneOffset.UTC
    private val r = routine(id = 1, time = LocalTime.of(7, 0), durationMinutes = 30)

    private fun active(routine: com.dailyflow.domain.model.Routine, iso: String) =
        RoutineSchedule.activeOccurrences(routine, at(iso), utc)

    // ---- activation window ----

    @Test fun `active from the start instant until the end, end exclusive`() {
        assertTrue(active(r, "2026-11-26T06:59:59Z").isEmpty())
        assertEquals(1, active(r, "2026-11-26T07:00:00Z").size)
        assertEquals(1, active(r, "2026-11-26T07:29:59Z").size)
        assertTrue(active(r, "2026-11-26T07:30:00Z").isEmpty())
    }

    @Test fun `occurrence carries its start and end`() {
        val o = active(r, "2026-11-26T07:10:00Z").single()
        assertEquals(at("2026-11-26T07:00:00Z"), o.start)
        assertEquals(at("2026-11-26T07:30:00Z"), o.end)
    }

    // ---- repeat days ----

    @Test fun `routine only occurs on its repeat days`() {
        val friday = r.copy(repeatDays = RepeatDays(setOf(DayOfWeek.FRIDAY)))
        assertTrue(active(friday, "2026-11-26T07:10:00Z").isEmpty()) // Thursday
        assertEquals(1, active(friday, "2026-11-27T07:10:00Z").size) // Friday
    }

    @Test fun `no repeat days means it never occurs`() {
        val never = r.copy(repeatDays = RepeatDays.None)
        assertTrue(active(never, "2026-11-26T07:10:00Z").isEmpty())
        assertNull(RoutineSchedule.nextStart(never, at("2026-11-26T00:00:00Z"), utc))
    }

    @Test fun `window that crosses midnight is active the next day and belongs to the start day`() {
        val night = routine(id = 2, time = LocalTime.of(23, 30), durationMinutes = 120, days = RepeatDays(setOf(DayOfWeek.THURSDAY)))
        assertEquals(1, active(night, "2026-11-26T23:45:00Z").size) // Thursday evening
        val spill = active(night, "2026-11-27T00:30:00Z").single() // Friday after midnight
        assertEquals(at("2026-11-26T23:30:00Z"), spill.start)
        assertTrue(active(night, "2026-11-27T01:30:00Z").isEmpty())

        val fridayOnly = night.copy(repeatDays = RepeatDays(setOf(DayOfWeek.FRIDAY)))
        assertTrue("Friday-start routine must not be active early Friday", active(fridayOnly, "2026-11-27T00:30:00Z").isEmpty())
    }

    @Test fun `24 hour routine is active all day without overlapping itself`() {
        val all = routine(id = 3, time = LocalTime.of(0, 0), durationMinutes = 1440)
        assertEquals(1, active(all, "2026-11-26T12:00:00Z").size)
        assertEquals(1, active(all, "2026-11-27T00:00:00Z").size) // yesterday's ended, today's started
    }

    // ---- next activation ----

    @Test fun `next start later today`() {
        val noon = routine(time = LocalTime.of(12, 0))
        assertEquals(at("2026-11-26T12:00:00Z"), RoutineSchedule.nextStart(noon, at("2026-11-26T10:00:00Z"), utc))
    }

    @Test fun `next start tomorrow when today's time has passed`() {
        assertEquals(at("2026-11-27T07:00:00Z"), RoutineSchedule.nextStart(r, at("2026-11-26T10:00:00Z"), utc))
    }

    @Test fun `next start is strictly after now`() {
        assertEquals(at("2026-11-27T07:00:00Z"), RoutineSchedule.nextStart(r, at("2026-11-26T07:00:00Z"), utc))
    }

    @Test fun `next start skips to the next matching weekday`() {
        val monday = r.copy(repeatDays = RepeatDays(setOf(DayOfWeek.MONDAY)))
        assertEquals(at("2026-11-30T07:00:00Z"), RoutineSchedule.nextStart(monday, at("2026-11-26T10:00:00Z"), utc))
    }

    @Test fun `same weekday next week when only today qualifies and it already passed`() {
        val thursday = r.copy(repeatDays = RepeatDays(setOf(DayOfWeek.THURSDAY)))
        assertEquals(at("2026-12-03T07:00:00Z"), RoutineSchedule.nextStart(thursday, at("2026-11-26T10:00:00Z"), utc))
    }

    // ---- time zones ----

    @Test fun `times are interpreted in the device zone`() {
        val ny = ZoneId.of("America/New_York")
        val o = RoutineSchedule.occurrenceOn(r, LocalDate.of(2026, 11, 26), ny)!!
        assertEquals(at("2026-11-26T12:00:00Z"), o.start) // 07:00 EST = 12:00Z
    }

    @Test fun `a time inside a DST gap moves forward instead of failing`() {
        val ny = ZoneId.of("America/New_York")
        val gap = routine(time = LocalTime.of(2, 30))
        val o = RoutineSchedule.occurrenceOn(gap, LocalDate.of(2026, 3, 8), ny)!! // clocks jump 02:00 -> 03:00
        assertEquals(at("2026-03-08T07:30:00Z"), o.start) // 03:30 EDT
    }

    // ---- monitoring lead-in and alarm timing ----

    private fun near(routine: com.dailyflow.domain.model.Routine, iso: String) =
        RoutineSchedule.occurrencesNear(routine, at(iso), RoutineSchedule.INEXACT_LEAD, utc)

    @Test fun `near includes active, imminent, and excludes far and finished occurrences`() {
        assertEquals(1, near(r, "2026-11-26T07:10:00Z").size) // active
        assertEquals(1, near(r, "2026-11-26T06:56:00Z").size) // starts in 4 min
        assertTrue(near(r, "2026-11-26T06:54:00Z").isEmpty()) // starts in 6 min
        assertTrue(near(r, "2026-11-26T07:30:00Z").isEmpty()) // just ended
    }

    @Test fun `near looks across midnight`() {
        val early = routine(id = 4, time = LocalTime.of(0, 2), durationMinutes = 10)
        assertEquals(1, near(early, "2026-11-25T23:58:00Z").size) // tomorrow's 00:02 start is 4 min away
    }

    @Test fun `exact alarms fire at the start time`() {
        assertEquals(at("2026-11-26T14:34:00Z"), RoutineSchedule.alarmTime(at("2026-11-26T14:34:00Z"), at("2026-11-26T14:00:00Z"), exact = true))
    }

    @Test fun `inexact alarms fire 5 minutes early to absorb Android's delay`() {
        assertEquals(at("2026-11-26T14:29:00Z"), RoutineSchedule.alarmTime(at("2026-11-26T14:34:00Z"), at("2026-11-26T14:00:00Z"), exact = false))
    }

    @Test fun `inexact alarm inside the lead window falls back to the start time`() {
        assertEquals(at("2026-11-26T14:34:00Z"), RoutineSchedule.alarmTime(at("2026-11-26T14:34:00Z"), at("2026-11-26T14:31:00Z"), exact = false))
    }
}
