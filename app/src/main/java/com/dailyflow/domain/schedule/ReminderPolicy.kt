package com.dailyflow.domain.schedule

import com.dailyflow.domain.model.ExecutionStatus
import com.dailyflow.domain.model.RoutineExecution
import java.time.Duration
import java.time.Instant

/** Tunable reminder behaviour. Constants for now; meant to become user settings later. */
object ReminderPolicy {
    /**
     * After the FIRST reminder of a routine occurrence, the reminder/block comes back every time a
     * matching app is (re)opened, until this long after that first reminder. It may outlast the routine's
     * own window. The user can end it early with Dismiss / Continue anyway / Start task.
     */
    val BLOCKADE: Duration = Duration.ofMinutes(10)

    /** True if a reminder was shown for this occurrence and its blockade period is still running. */
    fun isBlockadeOpen(executions: List<RoutineExecution>, now: Instant): Boolean =
        executions.any { it.status == ExecutionStatus.REMINDED && it.remindedAt?.plus(BLOCKADE)?.isAfter(now) == true }
}
