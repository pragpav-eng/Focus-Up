package com.dailyflow.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.dailyflow.data.local.entity.RoutineExecutionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineExecutionDao {
    @Insert
    suspend fun insert(execution: RoutineExecutionEntity): Long

    @Update
    suspend fun update(execution: RoutineExecutionEntity)

    @Query("SELECT * FROM routine_executions WHERE routineId = :routineId ORDER BY scheduledAtEpochMs DESC")
    fun observeForRoutine(routineId: Long): Flow<List<RoutineExecutionEntity>>

    @Query(
        "SELECT DISTINCT routineId FROM routine_executions " +
            "WHERE status = :status AND scheduledAtEpochMs >= :fromMs AND scheduledAtEpochMs < :toMs",
    )
    fun observeRoutineIdsWithStatus(status: String, fromMs: Long, toMs: Long): Flow<List<Long>>

    @Query(
        "DELETE FROM routine_executions WHERE routineId = :routineId AND status = :status " +
            "AND scheduledAtEpochMs >= :fromMs AND scheduledAtEpochMs < :toMs",
    )
    suspend fun deleteWithStatus(routineId: Long, status: String, fromMs: Long, toMs: Long)

    @Query("DELETE FROM routine_executions WHERE routineId = :routineId")
    suspend fun deleteAllForRoutine(routineId: Long)

    @Query("SELECT * FROM routine_executions WHERE routineId = :routineId AND scheduledAtEpochMs = :scheduledAtMs")
    suspend fun getForOccurrence(routineId: Long, scheduledAtMs: Long): List<RoutineExecutionEntity>
}
