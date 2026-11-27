package com.dailyflow.feature.applimits

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.R
import com.dailyflow.app.navigation.Routes
import com.dailyflow.domain.model.AppLimit
import com.dailyflow.domain.usecase.DeleteAppLimitUseCase
import com.dailyflow.domain.usecase.GetAppLimitUseCase
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import com.dailyflow.domain.usecase.SaveAppLimitUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppLimitEditUiState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val loadError: String? = null,
    val saveError: String? = null,
    val packageName: String? = null,
    val appLabels: Map<String, String> = emptyMap(),
    val limitText: String = "60",
    val thresholdPercent: Int = AppLimit.DEFAULT_WARNING_PERCENT,
    val enabled: Boolean = true,
    @StringRes val appError: Int? = null,
    @StringRes val limitError: Int? = null,
    val finished: Boolean = false,
)

@HiltViewModel
class AppLimitEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getAppLimit: GetAppLimitUseCase,
    private val saveAppLimit: SaveAppLimitUseCase,
    private val deleteAppLimit: DeleteAppLimitUseCase,
    private val getInstalledApps: GetInstalledAppsUseCase,
) : ViewModel() {

    private val limitId: Long = savedStateHandle[Routes.ARG_LIMIT_ID] ?: Routes.NEW_ID
    private val isEditing = limitId != Routes.NEW_ID

    private val _uiState = MutableStateFlow(AppLimitEditUiState(isEditing = isEditing, isLoading = isEditing))
    val uiState: StateFlow<AppLimitEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            getInstalledApps().onSuccess { apps ->
                _uiState.update { it.copy(appLabels = apps.associate { app -> app.packageName to app.label }) }
            }
        }
        if (isEditing) load()
    }

    private fun load() {
        viewModelScope.launch {
            runCatching { getAppLimit(limitId) }.fold(
                onSuccess = { limit ->
                    if (limit == null) {
                        _uiState.update { it.copy(isLoading = false, loadError = "This limit no longer exists.") }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                packageName = limit.packageName,
                                limitText = limit.dailyLimitMinutes.toString(),
                                thresholdPercent = limit.warningThresholdPercent,
                                enabled = limit.enabled,
                            )
                        }
                    }
                },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, loadError = e.message ?: "Could not load limit.") } },
            )
        }
    }

    /** Only allowed for new limits: an existing limit's app is fixed so a save can never overwrite another app's limit. */
    fun onAppSelected(packageName: String) {
        if (!isEditing) _uiState.update { it.copy(packageName = packageName, appError = null) }
    }

    fun onLimitChange(v: String) = _uiState.update { it.copy(limitText = v.filter(Char::isDigit).take(4), limitError = null) }
    fun onThresholdChange(v: Int) = _uiState.update { it.copy(thresholdPercent = v.coerceIn(1, 100)) }
    fun onEnabledChange(v: Boolean) = _uiState.update { it.copy(enabled = v) }

    fun save() {
        val s = _uiState.value
        if (s.isSaving) return
        val minutes = s.limitText.trim().toIntOrNull()
        val appError = if (s.packageName.isNullOrBlank()) R.string.error_app_required else null
        val limitError = if (minutes == null || minutes !in 1..24 * 60) R.string.error_limit_invalid else null
        if (appError != null || limitError != null) {
            _uiState.update { it.copy(appError = appError, limitError = limitError) }
            return
        }
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            val limit = AppLimit(
                id = if (isEditing) limitId else 0,
                packageName = checkNotNull(s.packageName),
                dailyLimitMinutes = checkNotNull(minutes),
                warningThresholdPercent = s.thresholdPercent,
                enabled = s.enabled,
            )
            saveAppLimit(limit).fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false, finished = true) } },
                onFailure = { e -> _uiState.update { it.copy(isSaving = false, saveError = e.message ?: "Could not save limit.") } },
            )
        }
    }

    fun delete() {
        if (!isEditing || _uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            deleteAppLimit(limitId).fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false, finished = true) } },
                onFailure = { e -> _uiState.update { it.copy(isSaving = false, saveError = e.message ?: "Could not delete limit.") } },
            )
        }
    }
}
