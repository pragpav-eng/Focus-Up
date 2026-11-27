package com.dailyflow.domain.repository

import com.dailyflow.domain.model.Routine
import kotlinx.coroutines.flow.Flow

interface RoutineRepository {
    fun observeRoutines(): Flow<List<Routine>>
    suspend fun getRoutine(id: Long): Routine?
    /** Inserts or updates the routine together with its selected apps; returns the routine id. */
    suspend fun saveRoutine(routine: Routine): Long
    suspend fun deleteRoutine(id: Long)
}
