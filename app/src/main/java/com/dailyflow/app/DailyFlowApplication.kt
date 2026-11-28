package com.dailyflow.app

import android.app.Application
import com.dailyflow.service.DfLog
import com.dailyflow.service.MonitoringCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class DailyFlowApplication : Application() {
    @Inject lateinit var coordinator: MonitoringCoordinator
    @Inject lateinit var audioFocus: com.dailyflow.service.AudioFocusHolder

    override fun onCreate() {
        super.onCreate()
        DfLog.init(this)
        // If the process died while the block had the sound muted, give the sound back.
        audioFocus.unmuteMusic()
        // Keeps alarms/monitoring in sync with the routines table for as long as the process lives.
        coordinator.startObserving()
    }
}
