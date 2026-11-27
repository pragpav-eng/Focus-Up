package com.dailyflow.app

import android.app.Application
import com.dailyflow.service.DfLog
import com.dailyflow.service.MonitoringCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class DailyFlowApplication : Application() {
    @Inject lateinit var coordinator: MonitoringCoordinator

    override fun onCreate() {
        super.onCreate()
        DfLog.init(this)
        // Keeps alarms/monitoring in sync with the routines table for as long as the process lives.
        coordinator.startObserving()
    }
}
