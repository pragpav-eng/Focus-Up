package com.dailyflow.feature.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.core.ui.UiState
import com.dailyflow.domain.model.Routine
import com.dailyflow.domain.usecase.DeleteRoutineUseCase
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import com.dailyflow.domain.usecase.ObserveRoutinesUseCase
import com.dailyflow.domain.usecase.SaveRoutineUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RoutinesUiState(
    val list: UiState<List<Routine>> = UiState.Loading,
    /** One-shot message (e.g. a failed toggle) shown in a snackbar, then cleared via [RoutinesViewModel.messageShown]. */
    val userMessage: String? = null,
    /** Package name -> app label, to show the associated apps by name (falls back to the package name). */
    val appLabels: Map<String, String> = emptyMap(),
)

@HiltViewModel
class RoutinesViewModel @Inject constructor(
    observeRoutines: ObserveRoutinesUseCase,
    private val saveRoutine: SaveRoutineUseCase,
    private val deleteRoutine: DeleteRoutineUseCase,
    getInstalledApps: GetInstalledAppsUseCase,
) : ViewModel() {

    private val message = MutableStateFlow<String?>(null)
    private val labels = MutableStateFlow<Map<String, String>>(emptyMap())

    init {
        viewModelScope.launch {
            getInstalledApps().onSuccess { apps -> labels.value = apps.associate { it.packageName to it.label } }
        }
    }

    val uiState: StateFlow<RoutinesUiState> = combine(
        observeRoutines()
            .map<List<Routine>, UiState<List<Routine>>> { if (it.isEmpty()) UiState.Empty else UiState.Content(it) }
            .catch { emit(UiState.Error(it.message ?: "Could not load routines.")) },
        message,
        labels,
    ) { list, msg, names -> RoutinesUiState(list, msg, names) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutinesUiState())

    fun setEnabled(routine: Routine, enabled: Boolean) {
        viewModelScope.launch {
            saveRoutine(routine.copy(enabled = enabled)).onFailure { message.value = it.message ?: "Could not update routine." }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            deleteRoutine(id).onFailure { message.value = it.message ?: "Could not delete routine." }
        }
    }

    fun messageShown() { message.value = null }
}
