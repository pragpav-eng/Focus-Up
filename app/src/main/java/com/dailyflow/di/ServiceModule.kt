package com.dailyflow.di

import com.dailyflow.core.common.ApplicationScope
import com.dailyflow.domain.repository.ActivationAlarmScheduler
import com.dailyflow.domain.repository.ForegroundEventSource
import com.dailyflow.domain.repository.MonitorServiceController
import com.dailyflow.domain.repository.SystemAccessChecker
import com.dailyflow.service.AlarmManagerScheduler
import com.dailyflow.service.AndroidSystemAccessChecker
import com.dailyflow.service.MonitorServiceControllerImpl
import com.dailyflow.service.UsageStatsEventSource
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ServiceModule {
    @Binds abstract fun bindAlarmScheduler(impl: AlarmManagerScheduler): ActivationAlarmScheduler
    @Binds abstract fun bindServiceController(impl: MonitorServiceControllerImpl): MonitorServiceController
    @Binds abstract fun bindAccessChecker(impl: AndroidSystemAccessChecker): SystemAccessChecker
    @Binds abstract fun bindEventSource(impl: UsageStatsEventSource): ForegroundEventSource

    companion object {
        @Provides @Singleton @ApplicationScope
        fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
