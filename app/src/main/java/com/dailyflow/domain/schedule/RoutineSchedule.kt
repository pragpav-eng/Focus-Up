package com.dailyflow.domain.schedule

import com.dailyflow.domain.model.Occurrence
import com.dailyflow.domain.model.Routine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Pure schedule maths for routines. A routine occurs on each weekday in [Routine.repeatDays]
 * (the weekday of its START), runs at [Routine.scheduledTime] for [Routine.durationMinutes].
 * Durations up to 24 h are allowed, so a window may spill into the next calendar day.
 * Whether a routine is *enabled* is the caller's concern.
 */
object RoutineSchedule {

    fun occurrenceOn(routine: Routine, date: LocalDate, zone: ZoneId): Occurrence? {
        if (date.dayOfWeek !in routine.repeatDays) return null
        // java.time resolves DST gaps/overlaps deterministically.
        val start = date.atTime(routine.scheduledTime).atZone(zone).toInstant()
        return Occurrence(routine.id, start, start.plusSeconds(routine.durationMinutes * 60L))
    }

    /** Occurrences whose window contains [now]. Looks at today's and yesterday's starts (max duration is 24 h). */
    fun activeOccurrences(routine: Routine, now: Instant, zone: ZoneId): List<Occurrence> {
        val today = now.atZone(zone).toLocalDate()
        return listOf(today.minusDays(1), today)
            .mapNotNull { occurrenceOn(routine, it, zone) }
            .filter { it.isActiveAt(now) }
    }

    /** First occurrence start strictly after [after], or null if the routine never repeats. */
    fun nextStart(routine: Routine, after: Instant, zone: ZoneId): Instant? {
        val today = after.atZone(zone).toLocalDate()
        // Start from yesterday to be safe around zone offsets; 9 days covers any weekly pattern.
        return (-1L..8L).asSequence()
            .mapNotNull { occurrenceOn(routine, today.plusDays(it), zone)?.start }
            .firstOrNull { it.isAfter(after) }
    }

    /**
     * Occurrences that are active now, start within [lead], or ended less than [lookBack] ago. Used to decide when the monitoring
     * service should be running: starting it a little early absorbs inexact-alarm drift, so a short
     * window is not over before monitoring begins.
     */
    fun occurrencesNear(
        routine: Routine,
        now: Instant,
        lead: java.time.Duration,
        zone: ZoneId,
        lookBack: java.time.Duration = java.time.Duration.ZERO,
    ): List<Occurrence> {
        val today = now.atZone(zone).toLocalDate()
        val horizon = now.plus(lead)
        return listOf(today.minusDays(1), today, today.plusDays(1))
            .mapNotNull { occurrenceOn(routine, it, zone) }
            .filter { !it.start.isAfter(horizon) && it.end.plus(lookBack).isAfter(now) }
    }

    /** How early monitoring starts when alarms are inexact (Android may delay them by minutes). */
    val INEXACT_LEAD: java.time.Duration = java.time.Duration.ofMinutes(5)

    /**
     * When the activation alarm should fire. Exact alarms fire at [start]. Inexact ones are fired
     * [INEXACT_LEAD] early so the delay Android adds does not push monitoring past a short window.
     */
    fun alarmTime(start: Instant, now: Instant, exact: Boolean): Instant {
        if (exact) return start
        val early = start.minus(INEXACT_LEAD)
        return if (early.isAfter(now)) early else start
    }
}
