package com.dailyflow.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.dailyflow.data.local.entity.RoutineAppEntity
import com.dailyflow.data.local.entity.RoutineEntity
import com.dailyflow.data.local.entity.RoutineWithApps
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RoutineDao {

    @Transaction
    @Query("SELECT * FROM routines ORDER BY scheduledMinuteOfDay ASC, title ASC")
    abstract fun observeRoutinesWithApps(): Flow<List<RoutineWithApps>>

    @Transaction
    @Query("SELECT * FROM routines WHERE id = :id")
    abstract suspend fun getRoutineWithApps(id: Long): RoutineWithApps?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertRoutine(routine: RoutineEntity): Long

    @Update
    protected abstract suspend fun updateRoutine(routine: RoutineEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertApps(apps: List<RoutineAppEntity>)

    @Query("DELETE FROM routine_apps WHERE routineId = :routineId")
    protected abstract suspend fun deleteAppsFor(routineId: Long)

    @Query("DELETE FROM routines WHERE id = :id")
    abstract suspend fun deleteRoutine(id: Long)

    /** Atomically writes a routine and replaces its selected apps. Returns the routine id. */
    @Transaction
    open suspend fun upsertRoutine(routine: RoutineEntity, packageNames: Set<String>): Long {
        val id = if (routine.id == 0L) {
            insertRoutine(routine)
        } else {
            updateRoutine(routine)
            routine.id
        }
        deleteAppsFor(id)
        insertApps(packageNames.map { RoutineAppEntity(routineId = id, packageName = it) })
        return id
    }
}
