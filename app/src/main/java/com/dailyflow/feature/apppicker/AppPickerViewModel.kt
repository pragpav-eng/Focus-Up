package com.dailyflow.feature.apppicker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.core.ui.UiState
import com.dailyflow.domain.model.InstalledApp
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [content] is already filtered by [query]; [UiState.Empty] means no app matches (or none installed). */
data class AppPickerUiState(
    val content: UiState<List<InstalledApp>> = UiState.Loading,
    val query: String = "",
)

@HiltViewModel
class AppPickerViewModel @Inject constructor(
    private val getInstalledApps: GetInstalledAppsUseCase,
) : ViewModel() {

    private var allApps: List<InstalledApp>? = null
    private val _uiState = MutableStateFlow(AppPickerUiState())
    val uiState: StateFlow<AppPickerUiState> = _uiState.asStateFlow()

    init { refresh() }

    /** Reloads the installed-app list (apps may have been installed/removed since last shown). */
    fun refresh() {
        viewModelScope.launch {
            getInstalledApps().fold(
                onSuccess = { allApps = it; publish() },
                onFailure = { e ->
                    _uiState.update { it.copy(content = UiState.Error(e.message ?: "Could not load installed apps.")) }
                },
            )
        }
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
        publish()
    }

    private fun publish() {
        val apps = allApps ?: return
        _uiState.update { state ->
            val q = state.query.trim()
            val visible = if (q.isEmpty()) apps else apps.filter {
                it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
            }
            state.copy(content = if (visible.isEmpty()) UiState.Empty else UiState.Content(visible))
        }
    }
}
