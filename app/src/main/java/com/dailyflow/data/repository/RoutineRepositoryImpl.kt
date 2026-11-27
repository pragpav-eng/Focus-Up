package com.dailyflow.data.repository

import com.dailyflow.data.local.dao.RoutineDao
import com.dailyflow.data.mapper.toDomain
import com.dailyflow.data.mapper.toEntity
import com.dailyflow.domain.model.Routine
import com.dailyflow.domain.repository.RoutineRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import javax.inject.Inject

class RoutineRepositoryImpl @Inject constructor(
    private val dao: RoutineDao,
    private val clock: Clock,
) : RoutineRepository {

    override fun observeRoutines(): Flow<List<Routine>> =
        dao.observeRoutinesWithApps().map { list -> list.map { it.toDomain() } }

    override suspend fun getRoutine(id: Long): Routine? = dao.getRoutineWithApps(id)?.toDomain()

    override suspend fun saveRoutine(routine: Routine): Long {
        val now = clock.millis()
        // Preserve the original creation time when updating.
        val createdAt = if (routine.id != 0L) {
            dao.getRoutineWithApps(routine.id)?.routine?.createdAtEpochMs ?: now
        } else {
            now
        }
        return dao.upsertRoutine(routine.toEntity(createdAt, now), routine.selectedPackages)
    }

    override suspend fun deleteRoutine(id: Long) = dao.deleteRoutine(id)
}
