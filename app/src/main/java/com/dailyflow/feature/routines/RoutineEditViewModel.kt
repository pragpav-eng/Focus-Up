package com.dailyflow.feature.routines

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.R
import com.dailyflow.app.navigation.Routes
import com.dailyflow.domain.model.RepeatDays
import com.dailyflow.domain.model.Routine
import com.dailyflow.domain.usecase.DeleteRoutineUseCase
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import com.dailyflow.domain.usecase.GetRoutineUseCase
import com.dailyflow.domain.usecase.SaveRoutineUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject

data class RoutineEditUiState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val loadError: String? = null,
    val saveError: String? = null,
    val title: String = "",
    val description: String = "",
    val time: LocalTime = LocalTime.of(8, 0),
    val durationText: String = "30",
    val repeatDays: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val enabled: Boolean = true,
    val blockMode: Boolean = false,
    val selectedPackages: Set<String> = emptySet(),
    /** package -> display label for selected apps; missing entries fall back to the package name. */
    val appLabels: Map<String, String> = emptyMap(),
    @StringRes val titleError: Int? = null,
    @StringRes val durationError: Int? = null,
    @StringRes val daysError: Int? = null,
    /** True once saved or deleted; the screen navigates back. */
    val finished: Boolean = false,
)

@HiltViewModel
class RoutineEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getRoutine: GetRoutineUseCase,
    private val saveRoutine: SaveRoutineUseCase,
    private val deleteRoutine: DeleteRoutineUseCase,
    private val getInstalledApps: GetInstalledAppsUseCase,
) : ViewModel() {

    private val routineId: Long = savedStateHandle[Routes.ARG_ROUTINE_ID] ?: Routes.NEW_ID
    private val isEditing = routineId != Routes.NEW_ID

    private val _uiState = MutableStateFlow(RoutineEditUiState(isEditing = isEditing, isLoading = isEditing))
    val uiState: StateFlow<RoutineEditUiState> = _uiState.asStateFlow()

    init {
        loadAppLabels()
        if (isEditing) load()
    }

    private fun load() {
        viewModelScope.launch {
            runCatching { getRoutine(routineId) }.fold(
                onSuccess = { routine ->
                    if (routine == null) {
                        _uiState.update { it.copy(isLoading = false, loadError = "This routine no longer exists.") }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                title = routine.title,
                                description = routine.description,
                                time = routine.scheduledTime,
                                durationText = routine.durationMinutes.toString(),
                                repeatDays = routine.repeatDays.days,
                                enabled = routine.enabled,
                                blockMode = routine.blockMode,
                                selectedPackages = routine.selectedPackages,
                            )
                        }
                    }
                },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, loadError = e.message ?: "Could not load routine.") } },
            )
        }
    }

    private fun loadAppLabels() {
        viewModelScope.launch {
            // Labels are cosmetic; on failure the UI shows package names.
            getInstalledApps().onSuccess { apps ->
                _uiState.update { it.copy(appLabels = apps.associate { app -> app.packageName to app.label }) }
            }
        }
    }

    fun onTitleChange(v: String) = _uiState.update { it.copy(title = v, titleError = null) }
    fun onDescriptionChange(v: String) = _uiState.update { it.copy(description = v) }
    fun onTimeChange(v: LocalTime) = _uiState.update { it.copy(time = v) }
    fun onDurationChange(v: String) = _uiState.update { it.copy(durationText = v.filter(Char::isDigit).take(4), durationError = null) }
    fun onEnabledChange(v: Boolean) = _uiState.update { it.copy(enabled = v) }
    fun onBlockModeChange(v: Boolean) = _uiState.update { it.copy(blockMode = v) }
    fun onAppsSelected(packages: Set<String>) = _uiState.update { it.copy(selectedPackages = packages) }
    fun onRemoveApp(packageName: String) = _uiState.update { it.copy(selectedPackages = it.selectedPackages - packageName) }

    fun onDayToggle(day: DayOfWeek) = _uiState.update {
        it.copy(repeatDays = if (day in it.repeatDays) it.repeatDays - day else it.repeatDays + day, daysError = null)
    }

    fun save() {
        val s = _uiState.value
        if (s.isSaving) return
        val duration = s.durationText.trim().toIntOrNull()
        val titleError = if (s.title.isBlank()) R.string.error_title_required else null
        val durationError = if (duration == null || duration !in 1..24 * 60) R.string.error_duration_invalid else null
        val daysError = if (s.repeatDays.isEmpty()) R.string.error_days_required else null
        if (titleError != null || durationError != null || daysError != null) {
            _uiState.update { it.copy(titleError = titleError, durationError = durationError, daysError = daysError) }
            return
        }
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            val routine = Routine(
                id = if (isEditing) routineId else 0,
                title = s.title,
                description = s.description.trim(),
                scheduledTime = s.time,
                durationMinutes = checkNotNull(duration),
                selectedPackages = s.selectedPackages,
                repeatDays = RepeatDays(s.repeatDays),
                enabled = s.enabled,
                blockMode = s.blockMode,
            )
            saveRoutine(routine).fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false, finished = true) } },
                onFailure = { e -> _uiState.update { it.copy(isSaving = false, saveError = e.message ?: "Could not save routine.") } },
            )
        }
    }

    fun delete() {
        if (!isEditing || _uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            deleteRoutine(routineId).fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false, finished = true) } },
                onFailure = { e -> _uiState.update { it.copy(isSaving = false, saveError = e.message ?: "Could not delete routine.") } },
            )
        }
    }
}
