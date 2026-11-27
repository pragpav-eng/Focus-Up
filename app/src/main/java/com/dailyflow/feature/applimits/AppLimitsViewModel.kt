package com.dailyflow.feature.applimits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.core.ui.UiState
import com.dailyflow.domain.model.AppLimit
import com.dailyflow.domain.usecase.DeleteAppLimitUseCase
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import com.dailyflow.domain.usecase.GetMonitoringReadinessUseCase
import com.dailyflow.domain.usecase.GetTodayUsageUseCase
import com.dailyflow.domain.usecase.ObserveAppLimitsUseCase
import com.dailyflow.domain.usecase.SaveAppLimitUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * A limit paired with a display label (falls back to the package name if the app is not resolvable) and
 * today's usage ([usedMinutes] is null while unknown, i.e. without Usage access).
 */
data class AppLimitItem(val limit: AppLimit, val label: String, val usedMinutes: Int? = null)

data class AppLimitsUiState(
    val list: UiState<List<AppLimitItem>> = UiState.Loading,
    val userMessage: String? = null,
    /** True when Usage access and overlay access are granted; otherwise limits can neither be tracked nor enforced. */
    val accessReady: Boolean = false,
)

@HiltViewModel
class AppLimitsViewModel @Inject constructor(
    private val observeAppLimits: ObserveAppLimitsUseCase,
    private val saveAppLimit: SaveAppLimitUseCase,
    private val deleteAppLimit: DeleteAppLimitUseCase,
    getInstalledApps: GetInstalledAppsUseCase,
    private val getTodayUsage: GetTodayUsageUseCase,
    private val getReadiness: GetMonitoringReadinessUseCase,
) : ViewModel() {

    private val labels = MutableStateFlow<Map<String, String>>(emptyMap())
    private val message = MutableStateFlow<String?>(null)
    private val readiness = MutableStateFlow(getReadiness())
    private val usage = MutableStateFlow<Map<String, Int>?>(null)

    init {
        viewModelScope.launch {
            getInstalledApps().onSuccess { apps -> labels.value = apps.associate { it.packageName to it.label } }
        }
    }

    val uiState: StateFlow<AppLimitsUiState> = combine(
        combine(observeAppLimits(), labels, usage) { limits, names, used ->
            val list: UiState<List<AppLimitItem>> =
                if (limits.isEmpty()) UiState.Empty
                else UiState.Content(limits.map { AppLimitItem(it, names[it.packageName] ?: it.packageName, used?.get(it.packageName)) })
            list
        }.catch { emit(UiState.Error(it.message ?: "Could not load app limits.")) },
        message,
        readiness,
    ) { list, msg, access -> AppLimitsUiState(list, msg, accessReady = access.canMonitor) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLimitsUiState())

    fun setEnabled(limit: AppLimit, enabled: Boolean) {
        viewModelScope.launch {
            saveAppLimit(limit.copy(enabled = enabled)).onFailure { message.value = it.message ?: "Could not update limit." }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            deleteAppLimit(id).onFailure { message.value = it.message ?: "Could not delete limit." }
        }
    }

    fun messageShown() { message.value = null }

    /**
     * Re-reads the special accesses (granted in system screens) and today's usage for every limited app.
     * Without Usage access the numbers would be wrong, so they stay unknown instead of showing 0.
     */
    fun refresh() {
        readiness.value = getReadiness()
        if (!readiness.value.usageAccess) {
            usage.value = null
            return
        }
        viewModelScope.launch {
            val packages = observeAppLimits().first().map { it.packageName }.toSet()
            usage.value = runCatching { getTodayUsage(packages) }.getOrNull()
        }
    }
}
