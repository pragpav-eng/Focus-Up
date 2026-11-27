package com.dailyflow.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.dailyflow.data.local.dao.AppLimitDao
import com.dailyflow.data.local.dao.RoutineDao
import com.dailyflow.data.local.dao.RoutineExecutionDao
import com.dailyflow.data.local.dao.TaskDao
import com.dailyflow.data.local.dao.UsageDao
import com.dailyflow.data.local.entity.AppLimitEntity
import com.dailyflow.data.local.entity.DailyUsageEntity
import com.dailyflow.data.local.entity.RoutineAppEntity
import com.dailyflow.data.local.entity.RoutineEntity
import com.dailyflow.data.local.entity.RoutineExecutionEntity
import com.dailyflow.data.local.entity.TaskEntity
import com.dailyflow.data.local.entity.UsageSessionEntity

@Database(
    entities = [
        RoutineEntity::class,
        RoutineAppEntity::class,
        AppLimitEntity::class,
        UsageSessionEntity::class,
        DailyUsageEntity::class,
        RoutineExecutionEntity::class,
        TaskEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class DailyFlowDatabase : RoomDatabase() {
    abstract fun routineDao(): RoutineDao
    abstract fun appLimitDao(): AppLimitDao
    abstract fun usageDao(): UsageDao
    abstract fun routineExecutionDao(): RoutineExecutionDao
    abstract fun taskDao(): TaskDao

    companion object {
        const val NAME = "dailyflow.db"
    }
}
