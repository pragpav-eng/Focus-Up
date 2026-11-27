package com.dailyflow.di

import com.dailyflow.data.repository.AppLimitRepositoryImpl
import com.dailyflow.data.repository.InstalledAppsRepositoryImpl
import com.dailyflow.data.repository.RoutineExecutionRepositoryImpl
import com.dailyflow.data.repository.RoutineRepositoryImpl
import com.dailyflow.domain.repository.AppLimitRepository
import com.dailyflow.domain.repository.InstalledAppsRepository
import com.dailyflow.domain.repository.RoutineExecutionRepository
import com.dailyflow.domain.repository.RoutineRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton
    abstract fun bindRoutineRepository(impl: RoutineRepositoryImpl): RoutineRepository

    @Binds @Singleton
    abstract fun bindAppLimitRepository(impl: AppLimitRepositoryImpl): AppLimitRepository

    @Binds @Singleton
    abstract fun bindTaskRepository(impl: com.dailyflow.data.repository.TaskRepositoryImpl): com.dailyflow.domain.repository.TaskRepository

    @Binds @Singleton
    abstract fun bindUsageRepository(impl: com.dailyflow.data.repository.UsageRepositoryImpl): com.dailyflow.domain.repository.UsageRepository

    @Binds @Singleton
    abstract fun bindLimitNoticeRepository(impl: com.dailyflow.data.repository.LimitNoticeRepositoryImpl): com.dailyflow.domain.repository.LimitNoticeRepository

    @Binds @Singleton
    abstract fun bindOnboardingRepository(impl: com.dailyflow.data.repository.OnboardingRepositoryImpl): com.dailyflow.domain.repository.OnboardingRepository

    @Binds @Singleton
    abstract fun bindBypassRepository(impl: com.dailyflow.data.repository.BypassRepositoryImpl): com.dailyflow.domain.repository.BypassRepository

    @Binds @Singleton
    abstract fun bindInstalledAppsRepository(impl: InstalledAppsRepositoryImpl): InstalledAppsRepository

    @Binds @Singleton
    abstract fun bindRoutineExecutionRepository(impl: RoutineExecutionRepositoryImpl): RoutineExecutionRepository
}
