package com.dailyflow.domain.model

import java.time.Instant

enum class ExecutionStatus { SCHEDULED, REMINDED, STARTED, COMPLETED, SNOOZED, SKIPPED }

/** Persisted state of one routine occurrence (see [Occurrence]); used to avoid repeating reminders. */
data class RoutineExecution(
    val routineId: Long,
    val scheduledAt: Instant,
    val status: ExecutionStatus,
    val snoozedUntil: Instant? = null,
    /** When the first reminder of this occurrence was shown (start of its blockade period). */
    val remindedAt: Instant? = null,
)
