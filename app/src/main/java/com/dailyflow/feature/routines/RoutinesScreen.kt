package com.dailyflow.feature.routines

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyflow.R
import com.dailyflow.core.designsystem.Spacing
import com.dailyflow.core.ui.ConfirmDeleteDialog
import com.dailyflow.core.ui.LoadingView
import com.dailyflow.core.ui.MessageView
import com.dailyflow.core.ui.ScreenScaffold
import com.dailyflow.core.ui.UiState
import com.dailyflow.core.ui.formatDays
import com.dailyflow.core.ui.formatMinutes
import com.dailyflow.core.ui.formatShort
import com.dailyflow.domain.model.Routine

@Composable
fun RoutinesScreen(
    onAddRoutine: () -> Unit,
    onEditRoutine: (Long) -> Unit,
    viewModel: RoutinesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<Routine?>(null) }

    LaunchedEffect(state.userMessage) {
        state.userMessage?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddRoutine,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.routines_add)) },
            )
        },
    ) { padding ->
        ScreenScaffold(
            stringResource(R.string.nav_routines),
            stringResource(R.string.routines_subtitle),
            Modifier.padding(padding),
        ) {
            when (val s = state.list) {
                UiState.Loading -> LoadingView()
                UiState.Empty -> MessageView(
                    Icons.Outlined.EventRepeat,
                    stringResource(R.string.routines_empty_title),
                    stringResource(R.string.routines_empty_message),
                )
                is UiState.Error -> MessageView(
                    Icons.Outlined.ErrorOutline, stringResource(R.string.error_title), s.message, isError = true,
                )
                is UiState.Content -> RoutineList(
                    s.data, onEditRoutine, viewModel::setEnabled, onDelete = { pendingDelete = it },
                )
            }
        }
    }

    pendingDelete?.let { routine ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.routine_delete_title),
            message = stringResource(R.string.routine_delete_message, routine.title),
            onConfirm = { viewModel.delete(routine.id); pendingDelete = null },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun RoutineList(
    routines: List<Routine>,
    onEdit: (Long) -> Unit,
    onToggle: (Routine, Boolean) -> Unit,
    onDelete: (Routine) -> Unit,
) {
    LazyColumn(
        // Bottom padding keeps the last card clear of the FAB.
        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        items(routines, key = { it.id }) { routine ->
            Card(Modifier.fillMaxWidth().clickable { onEdit(routine.id) }) {
                Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(routine.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${routine.scheduledTime.formatShort()} · ${routine.durationMinutes.formatMinutes()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            routine.repeatDays.days.formatDays(stringResource(R.string.every_day)) + " · " +
                                pluralStringResource(R.plurals.apps_count, routine.selectedPackages.size, routine.selectedPackages.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = routine.enabled, onCheckedChange = { onToggle(routine, it) })
                    IconButton(onClick = { onDelete(routine) }) {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.action_delete))
                    }
                }
            }
        }
    }
}
