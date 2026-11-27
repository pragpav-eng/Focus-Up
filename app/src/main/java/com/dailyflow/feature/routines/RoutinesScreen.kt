package com.dailyflow.feature.routines

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.dailyflow.core.ui.UiState
import com.dailyflow.core.ui.formatDays
import com.dailyflow.core.ui.formatMinutes
import com.dailyflow.core.ui.formatShort
import com.dailyflow.domain.model.Routine

/**
 * The Routines list. It is embedded in the App Limits screen (the "Routines" tab), which owns the
 * scaffold, FAB and snackbar host; messages from this ViewModel are shown through [snackbar].
 */
@Composable
fun RoutinesContent(
    onEditRoutine: (Long) -> Unit,
    snackbar: SnackbarHostState,
    viewModel: RoutinesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<Routine?>(null) }

    LaunchedEffect(state.userMessage) {
        state.userMessage?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }

    when (val s = state.list) {
        UiState.Loading -> LoadingView()
        // Bottom padding keeps the message clear of the Add button.
        UiState.Empty -> MessageView(
            Icons.Outlined.EventRepeat,
            stringResource(R.string.routines_empty_title),
            stringResource(R.string.routines_empty_message),
            Modifier.padding(bottom = 96.dp),
        )
        is UiState.Error -> MessageView(
            Icons.Outlined.ErrorOutline, stringResource(R.string.error_title), s.message,
            Modifier.padding(bottom = 96.dp), isError = true,
        )
        is UiState.Content -> RoutineList(s.data, state.appLabels, onEditRoutine, viewModel::setEnabled, onDelete = { pendingDelete = it })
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
    labels: Map<String, String>,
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
            Card(Modifier.fillMaxWidth().clickable { onEdit(routine.id) }, shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(routine.title, style = MaterialTheme.typography.titleMedium)
                        if (routine.description.isNotBlank()) {
                            Text(
                                routine.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                        Text(
                            "${routine.scheduledTime.formatShort()} · ${routine.durationMinutes.formatMinutes()}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        Text(
                            routine.repeatDays.days.formatDays(stringResource(R.string.every_day)) + " · " +
                                pluralStringResource(R.plurals.apps_count, routine.selectedPackages.size, routine.selectedPackages.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        appNames(routine, labels)?.let {
                            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Text(
                            stringResource(if (routine.enabled) R.string.routine_active else R.string.routine_inactive),
                            style = MaterialTheme.typography.labelMedium,
                            // Violet (not green) for text: Sage has too little contrast on Lavender Grey cards.
                            color = if (routine.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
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

/** "Instagram, YouTube +2 more" (labels sorted for a stable display), or null when no apps are linked. */
@Composable
private fun appNames(routine: Routine, labels: Map<String, String>): String? {
    if (routine.selectedPackages.isEmpty()) return null
    val names = routine.selectedPackages.map { labels[it] ?: it }.sorted()
    val shown = names.take(2).joinToString(", ")
    return if (names.size > 2) stringResource(R.string.routine_apps_more, shown, names.size - 2) else shown
}
