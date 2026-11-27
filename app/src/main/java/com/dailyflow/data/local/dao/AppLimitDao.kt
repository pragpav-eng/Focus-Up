package com.dailyflow.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dailyflow.data.local.entity.AppLimitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppLimitDao {
    @Query("SELECT * FROM app_limits ORDER BY packageName ASC")
    fun observeAll(): Flow<List<AppLimitEntity>>

    @Query("SELECT * FROM app_limits WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): AppLimitEntity?

    @Query("SELECT * FROM app_limits WHERE id = :id")
    suspend fun getById(id: Long): AppLimitEntity?

    /** The unique index on packageName makes REPLACE behave as an upsert keyed by package. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(limit: AppLimitEntity): Long

    @Query("DELETE FROM app_limits WHERE id = :id")
    suspend fun delete(id: Long)
}
