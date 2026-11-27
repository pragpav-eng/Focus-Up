package com.dailyflow.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.core.ui.UiState
import com.dailyflow.domain.model.Task
import com.dailyflow.domain.model.TodayRoutine
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import com.dailyflow.domain.usecase.GetMonitoringReadinessUseCase
import com.dailyflow.domain.usecase.ObserveAppLimitsUseCase
import com.dailyflow.domain.usecase.ObservePendingTasksUseCase
import com.dailyflow.domain.usecase.ObserveTodayRoutinesUseCase
import com.dailyflow.domain.usecase.SetRoutineCompletedTodayUseCase
import com.dailyflow.feature.applimits.AppLimitItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeContent(
    val todayRoutines: List<TodayRoutine>,
    val limits: List<AppLimitItem>,
    /** Pending tasks, most important first. */
    val tasks: List<Task> = emptyList(),
    /** True when some of today's routines have apps selected but required access (usage/overlay) is missing. */
    val remindersBlocked: Boolean = false,
) {
    val completedCount: Int get() = todayRoutines.count { it.completed }
    val pendingCount: Int get() = todayRoutines.size - completedCount
}

data class HomeUiState(
    val content: UiState<HomeContent> = UiState.Loading,
    val userMessage: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeTodayRoutines: ObserveTodayRoutinesUseCase,
    observeAppLimits: ObserveAppLimitsUseCase,
    private val setCompleted: SetRoutineCompletedTodayUseCase,
    private val getReadiness: GetMonitoringReadinessUseCase,
    observePendingTasks: ObservePendingTasksUseCase,
    getInstalledApps: GetInstalledAppsUseCase,
) : ViewModel() {

    private val labels = MutableStateFlow<Map<String, String>>(emptyMap())
    private val message = MutableStateFlow<String?>(null)
    private val readiness = MutableStateFlow(getReadiness())

    init {
        viewModelScope.launch {
            getInstalledApps().onSuccess { apps -> labels.value = apps.associate { it.packageName to it.label } }
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        combine(observeTodayRoutines(), observeAppLimits(), labels, readiness, observePendingTasks()) { routines, limits, names, access, tasks ->
            val content: UiState<HomeContent> = UiState.Content(
                HomeContent(
                    routines,
                    limits.map { AppLimitItem(it, names[it.packageName] ?: it.packageName) },
                    tasks = tasks,
                    remindersBlocked = !access.canMonitor && routines.any { it.routine.selectedPackages.isNotEmpty() },
                ),
            )
            content
        }.catch { emit(UiState.Error(it.message ?: "Could not load your dashboard.")) },
        message,
    ) { content, msg -> HomeUiState(content, msg) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun setRoutineCompleted(item: TodayRoutine, completed: Boolean) {
        viewModelScope.launch {
            setCompleted(item.routine.id, item.routine.scheduledTime, completed)
                .onFailure { message.value = it.message ?: "Could not update routine." }
        }
    }

    /** Special accesses are granted outside the app; re-read them when the screen is shown. */
    fun refreshReadiness() { readiness.value = getReadiness() }

    fun messageShown() { message.value = null }
}
