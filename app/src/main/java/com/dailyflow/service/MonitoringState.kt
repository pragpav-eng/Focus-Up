package com.dailyflow.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Whether the monitoring service is actually running right now (so the UI never claims otherwise). */
@Singleton
class MonitoringState @Inject constructor() {
    private val _running = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _running.asStateFlow()
    fun setRunning(running: Boolean) { _running.value = running }
}
