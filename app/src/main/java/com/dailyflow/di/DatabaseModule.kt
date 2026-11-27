package com.dailyflow.di

import android.content.Context
import androidx.room.Room
import com.dailyflow.data.local.DailyFlowDatabase
import com.dailyflow.data.local.MIGRATION_1_2
import com.dailyflow.data.local.MIGRATION_2_3
import com.dailyflow.data.local.MIGRATION_3_4
import com.dailyflow.data.local.MIGRATION_4_5
import com.dailyflow.data.local.dao.AppLimitDao
import com.dailyflow.data.local.dao.RoutineDao
import com.dailyflow.data.local.dao.RoutineExecutionDao
import com.dailyflow.data.local.dao.UsageDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): DailyFlowDatabase =
        // No fallbackToDestructiveMigration: user data must never be silently dropped.
        Room.databaseBuilder(context, DailyFlowDatabase::class.java, DailyFlowDatabase.NAME)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .build()

    @Provides fun provideRoutineDao(db: DailyFlowDatabase): RoutineDao = db.routineDao()
    @Provides fun provideAppLimitDao(db: DailyFlowDatabase): AppLimitDao = db.appLimitDao()
    @Provides fun provideUsageDao(db: DailyFlowDatabase): UsageDao = db.usageDao()
    @Provides fun provideTaskDao(db: DailyFlowDatabase): com.dailyflow.data.local.dao.TaskDao = db.taskDao()
    @Provides fun provideRoutineExecutionDao(db: DailyFlowDatabase): RoutineExecutionDao = db.routineExecutionDao()
}
