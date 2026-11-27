package com.dailyflow.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.core.ui.AccessKind
import com.dailyflow.domain.model.MonitoringReadiness
import com.dailyflow.domain.repository.OnboardingRepository
import com.dailyflow.domain.usecase.GetMonitoringReadinessUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val readiness: MonitoringReadiness,
    /** Accesses the user has tapped Allow for. If still not granted after returning, we explain the impact. */
    val attempted: Set<AccessKind> = emptySet(),
    val notificationDenied: Boolean = false,
) {
    private val items get() = AccessKind.applicableEntries
    fun granted(kind: AccessKind) = kind.isGranted(readiness)
    val allGranted get() = items.all(::granted)
    val requiredGranted get() = items.filter { it.required }.all(::granted)
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val getReadiness: GetMonitoringReadinessUseCase,
    private val repository: OnboardingRepository,
) : ViewModel() {

    private val readiness = MutableStateFlow(getReadiness())
    private val attempted = MutableStateFlow<Set<AccessKind>>(emptySet())
    private val notificationDenied = MutableStateFlow(false)

    val uiState: StateFlow<OnboardingUiState> = combine(readiness, attempted, notificationDenied, ::OnboardingUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnboardingUiState(readiness.value))

    /** Whether onboarding was already completed; null until the stored value is read. Used for the start destination. */
    val completed: StateFlow<Boolean?> = MutableStateFlow<Boolean?>(null).also { out ->
        viewModelScope.launch { repository.completed.collect { out.value = it } }
    }

    /** Accesses are granted in system screens, so this is called on every resume: never assume a tap granted anything. */
    fun refresh() { readiness.value = getReadiness() }

    fun allowTapped(kind: AccessKind) { attempted.update { it + kind } }

    /** The runtime dialog answered. Denial may be permanent (no dialog next time), so route later taps to Settings. */
    fun notificationResult(granted: Boolean) {
        notificationDenied.value = !granted
        refresh()
    }

    /** Marks onboarding done (all granted, or the user chose to continue with limited functionality). */
    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.markCompleted()
            onDone()
        }
    }
}
