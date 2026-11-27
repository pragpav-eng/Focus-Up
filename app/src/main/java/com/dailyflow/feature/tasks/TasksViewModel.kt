package com.dailyflow.feature.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.core.ui.UiState
import com.dailyflow.domain.model.Task
import com.dailyflow.domain.usecase.DeleteTaskUseCase
import com.dailyflow.domain.usecase.ObserveTasksUseCase
import com.dailyflow.domain.usecase.SetTaskDoneUseCase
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

data class TasksUiState(
    val list: UiState<List<Task>> = UiState.Loading,
    val userMessage: String? = null,
)

@HiltViewModel
class TasksViewModel @Inject constructor(
    observeTasks: ObserveTasksUseCase,
    private val setDone: SetTaskDoneUseCase,
    private val deleteTask: DeleteTaskUseCase,
) : ViewModel() {

    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TasksUiState> = combine(
        observeTasks()
            .map<List<Task>, UiState<List<Task>>> { if (it.isEmpty()) UiState.Empty else UiState.Content(it) }
            .catch { emit(UiState.Error(it.message ?: "Could not load tasks.")) },
        message,
    ) { list, msg -> TasksUiState(list, msg) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUiState())

    fun setDone(task: Task, done: Boolean) {
        viewModelScope.launch { setDone(task.id, done).onFailure { message.value = it.message ?: "Could not update task." } }
    }

    fun delete(id: Long) {
        viewModelScope.launch { deleteTask(id).onFailure { message.value = it.message ?: "Could not delete task." } }
    }

    fun messageShown() { message.value = null }
}
