package com.dailyflow.domain.model

import java.time.Instant

/** One concrete run of a routine: [start, end). Identified by (routineId, start). */
data class Occurrence(val routineId: Long, val start: Instant, val end: Instant) {
    fun isActiveAt(now: Instant): Boolean = !now.isBefore(start) && now.isBefore(end)
}

/** A routine whose occurrence window contains "now". */
data class ActiveRoutine(val routine: Routine, val occurrence: Occurrence)

/** An active routine that should be shown to the user because a matching app is in the foreground. */
data class ReminderCandidate(
    val routine: Routine,
    val occurrence: Occurrence,
    /** Until when this reminder/block may stay on screen: the end of its blockade period. */
    val activeUntil: Instant = occurrence.end,
)

/** GO_HOME: the user chose to leave the app from the full-screen block (counts as acting on the reminder). */
/** CONTINUE_ANYWAY is the user's tap on an exhausted app limit; DISMISS then closes the overlay (after any reaction GIF). */
enum class ReminderAction { START_TASK, REMIND_LATER, DISMISS, GO_HOME, CONTINUE_ANYWAY }
