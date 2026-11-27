package com.dailyflow.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dailyflow.data.local.entity.DailyUsageEntity
import com.dailyflow.data.local.entity.UsageSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageDao {
    @Insert
    suspend fun insertSession(session: UsageSessionEntity): Long

    @Query("SELECT * FROM usage_sessions WHERE startEpochMs >= :fromMs AND startEpochMs < :toMs ORDER BY startEpochMs")
    suspend fun getSessionsBetween(fromMs: Long, toMs: Long): List<UsageSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyUsage(usage: DailyUsageEntity)

    @Query("SELECT * FROM daily_usage WHERE epochDay BETWEEN :fromDay AND :toDay ORDER BY epochDay")
    fun observeDailyUsage(fromDay: Long, toDay: Long): Flow<List<DailyUsageEntity>>
}
