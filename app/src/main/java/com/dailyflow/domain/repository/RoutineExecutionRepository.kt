package com.dailyflow.domain.repository

import com.dailyflow.domain.model.ExecutionStatus
import com.dailyflow.domain.model.RoutineExecution
import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface RoutineExecutionRepository {
    /** Ids of routines with a COMPLETED execution scheduled in [from, to). */
    fun observeCompletedRoutineIds(from: Instant, to: Instant): Flow<Set<Long>>
    suspend fun markCompleted(routineId: Long, scheduledAt: Instant, completedAt: Instant)
    suspend fun clearCompleted(routineId: Long, from: Instant, to: Instant)

    /** All stored executions (any status) for one occurrence. */
    suspend fun getForOccurrence(routineId: Long, scheduledAt: Instant): List<RoutineExecution>

    /** Sets the reminder lifecycle state of an occurrence, creating the row if needed. A null [remindedAt] keeps the stored value. COMPLETED rows are never touched. */
    suspend fun recordReminderState(
        routineId: Long,
        scheduledAt: Instant,
        status: ExecutionStatus,
        snoozedUntil: Instant?,
        remindedAt: Instant?,
        now: Instant,
    )

    /** Forgets every execution of a routine (used when the test routine is re-armed). */
    suspend fun clearForRoutine(routineId: Long)
}
