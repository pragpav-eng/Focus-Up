package com.dailyflow.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.domain.model.MonitoringReadiness
import com.dailyflow.domain.usecase.GetMonitoringReadinessUseCase
import com.dailyflow.service.MonitoringCoordinator
import com.dailyflow.service.MonitoringState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val readiness: MonitoringReadiness,
    /** True only while the foreground service is really running. */
    val monitoringRunning: Boolean,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val getReadiness: GetMonitoringReadinessUseCase,
    private val coordinator: MonitoringCoordinator,
    monitoringState: MonitoringState,
) : ViewModel() {

    private val readiness = MutableStateFlow(getReadiness())

    val uiState: StateFlow<SettingsUiState> = combine(readiness, monitoringState.isRunning) { r, running -> SettingsUiState(r, running) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(readiness.value, false))

    /**
     * Special accesses change outside the app, so re-read them whenever the screen is shown, and
     * re-sync so that monitoring starts right away if access was just granted during a routine window.
     */
    fun refresh() {
        readiness.value = getReadiness()
        viewModelScope.launch { coordinator.sync("settings refresh") }
    }
}
