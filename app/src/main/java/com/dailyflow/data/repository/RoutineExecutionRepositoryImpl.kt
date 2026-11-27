package com.dailyflow.data.repository

import com.dailyflow.data.local.dao.RoutineExecutionDao
import com.dailyflow.data.local.entity.RoutineExecutionEntity
import com.dailyflow.data.local.entity.RoutineExecutionStatus
import com.dailyflow.domain.model.ExecutionStatus
import com.dailyflow.domain.model.RoutineExecution
import com.dailyflow.domain.repository.RoutineExecutionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

class RoutineExecutionRepositoryImpl @Inject constructor(
    private val dao: RoutineExecutionDao,
) : RoutineExecutionRepository {

    private val completed = RoutineExecutionStatus.COMPLETED.name

    override fun observeCompletedRoutineIds(from: Instant, to: Instant): Flow<Set<Long>> =
        dao.observeRoutineIdsWithStatus(completed, from.toEpochMilli(), to.toEpochMilli()).map { it.toSet() }

    override suspend fun markCompleted(routineId: Long, scheduledAt: Instant, completedAt: Instant) {
        dao.insert(
            RoutineExecutionEntity(
                routineId = routineId,
                scheduledAtEpochMs = scheduledAt.toEpochMilli(),
                startedAtEpochMs = completedAt.toEpochMilli(),
                completedAtEpochMs = completedAt.toEpochMilli(),
                status = completed,
            ),
        )
    }

    override suspend fun clearCompleted(routineId: Long, from: Instant, to: Instant) =
        dao.deleteWithStatus(routineId, completed, from.toEpochMilli(), to.toEpochMilli())

    override suspend fun getForOccurrence(routineId: Long, scheduledAt: Instant): List<RoutineExecution> =
        dao.getForOccurrence(routineId, scheduledAt.toEpochMilli()).map {
            RoutineExecution(
                routineId = it.routineId,
                scheduledAt = Instant.ofEpochMilli(it.scheduledAtEpochMs),
                status = ExecutionStatus.valueOf(it.status),
                snoozedUntil = it.snoozedUntilEpochMs?.let(Instant::ofEpochMilli),
                remindedAt = it.remindedAtEpochMs?.let(Instant::ofEpochMilli),
            )
        }

    override suspend fun recordReminderState(
        routineId: Long,
        scheduledAt: Instant,
        status: ExecutionStatus,
        snoozedUntil: Instant?,
        remindedAt: Instant?,
        now: Instant,
    ) {
        val scheduledMs = scheduledAt.toEpochMilli()
        val existing = dao.getForOccurrence(routineId, scheduledMs).firstOrNull { it.status != completed }
        val startedAt = if (status == ExecutionStatus.STARTED) now.toEpochMilli() else existing?.startedAtEpochMs
        val remindedMs = remindedAt?.toEpochMilli() ?: existing?.remindedAtEpochMs
        if (existing == null) {
            dao.insert(
                RoutineExecutionEntity(
                    routineId = routineId,
                    scheduledAtEpochMs = scheduledMs,
                    startedAtEpochMs = startedAt,
                    status = status.name,
                    snoozedUntilEpochMs = snoozedUntil?.toEpochMilli(),
                    remindedAtEpochMs = remindedMs,
                ),
            )
        } else {
            dao.update(
                existing.copy(
                    status = status.name,
                    startedAtEpochMs = startedAt,
                    snoozedUntilEpochMs = snoozedUntil?.toEpochMilli(),
                    remindedAtEpochMs = remindedMs,
                ),
            )
        }
    }

    override suspend fun clearForRoutine(routineId: Long) = dao.deleteAllForRoutine(routineId)
}
