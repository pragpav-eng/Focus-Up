package com.dailyflow.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyflow.R
import com.dailyflow.core.designsystem.Spacing
import com.dailyflow.core.ui.AppIcon
import com.dailyflow.core.ui.LoadingView
import com.dailyflow.core.ui.MessageView
import com.dailyflow.core.ui.ScreenScaffold
import com.dailyflow.core.ui.UiState
import com.dailyflow.core.ui.formatMinutes
import com.dailyflow.core.ui.formatShort
import com.dailyflow.feature.tasks.PriorityBadge
import com.dailyflow.feature.tasks.labelRes

@Composable
fun HomeScreen(
    onAddRoutine: () -> Unit,
    onOpenRoutines: () -> Unit,
    onEditRoutine: (Long) -> Unit,
    onAddLimit: () -> Unit,
    onOpenLimits: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddTask: () -> Unit,
    onEditTask: (Long) -> Unit,
    onOpenTasks: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refreshReadiness() }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.userMessage) {
        state.userMessage?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
    ScreenScaffold(stringResource(R.string.nav_home), stringResource(R.string.home_subtitle), Modifier.padding(padding)) {
        when (val s = state.content) {
            UiState.Loading -> LoadingView()
            // Home always has content (zero routines/limits is valid), so Empty is never produced.
            UiState.Empty -> Unit
            is UiState.Error -> MessageView(
                Icons.Outlined.ErrorOutline, stringResource(R.string.error_title), s.message, isError = true,
            )
            is UiState.Content -> {
                HomeContentView(s.data, viewModel, onAddRoutine, onOpenRoutines, onEditRoutine, onAddLimit, onOpenLimits, onOpenSettings, onAddTask, onEditTask, onOpenTasks)
            }
        }
    }
    }
}

@Composable
private fun HomeContentView(
    content: HomeContent,
    viewModel: HomeViewModel,
    onAddRoutine: () -> Unit,
    onOpenRoutines: () -> Unit,
    onEditRoutine: (Long) -> Unit,
    onAddLimit: () -> Unit,
    onOpenLimits: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddTask: () -> Unit,
    onEditTask: (Long) -> Unit,
    onOpenTasks: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (content.remindersBlocked) {
            item {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Column(Modifier.padding(Spacing.md)) {
                        Text(stringResource(R.string.home_reminders_blocked_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                        Text(stringResource(R.string.home_reminders_blocked_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                        TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.home_reminders_blocked_action)) }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SummaryCard(stringResource(R.string.home_pending), content.pendingCount, Modifier.weight(1f))
                SummaryCard(stringResource(R.string.home_completed), content.completedCount, Modifier.weight(1f))
            }
        }
        item {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                FilledTonalButton(onClick = onAddRoutine) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.home_new_routine))
                }
                FilledTonalButton(onClick = onAddLimit) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.home_new_limit))
                }
                FilledTonalButton(onClick = onAddTask) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.home_new_task))
                }
            }
        }
        item { SectionHeader(stringResource(R.string.home_tasks), stringResource(R.string.home_view_all), onOpenTasks) }
        if (content.tasks.isEmpty()) {
            item { EmptyHint(stringResource(R.string.home_no_tasks)) }
        } else {
            items(content.tasks.take(3), key = { "task-${it.id}" }) { task ->
                Card(Modifier.fillMaxWidth().clickable { onEditTask(task.id) }) {
                    Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(task.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                stringResource(task.category.labelRes()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        PriorityBadge(task.priority)
                    }
                }
            }
        }
        item { SectionHeader(stringResource(R.string.home_today_routines), stringResource(R.string.home_view_all), onOpenRoutines) }
        if (content.todayRoutines.isEmpty()) {
            item { EmptyHint(stringResource(R.string.home_no_routines_today)) }
        } else {
            items(content.todayRoutines, key = { "routine-${it.routine.id}" }) { item ->
                Card(Modifier.fillMaxWidth().clickable { onEditRoutine(item.routine.id) }) {
                    Row(Modifier.padding(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = item.completed, onCheckedChange = { viewModel.setRoutineCompleted(item, it) })
                        Column(Modifier.weight(1f)) {
                            Text(item.routine.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${item.routine.scheduledTime.formatShort()} · ${item.routine.durationMinutes.formatMinutes()}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        item { SectionHeader(stringResource(R.string.home_app_limits), stringResource(R.string.home_view_all), onOpenLimits) }
        if (content.limits.isEmpty()) {
            item { EmptyHint(stringResource(R.string.home_no_limits)) }
        } else {
            items(content.limits, key = { "limit-${it.limit.id}" }) { item ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(item.limit.packageName, size = 32.dp)
                        Spacer(Modifier.width(Spacing.md))
                        Column(Modifier.weight(1f)) {
                            Text(item.label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                stringResource(
                                    R.string.limit_summary,
                                    item.limit.dailyLimitMinutes.formatMinutes(),
                                    item.limit.warningThresholdPercent,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, actionLabel: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SummaryCard(label: String, value: Int, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(Spacing.md)) {
            Text(value.toString(), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}
