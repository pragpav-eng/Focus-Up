package com.dailyflow.feature.applimits

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.saveable.rememberSaveable
import com.dailyflow.feature.routines.RoutinesContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassEmpty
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
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import kotlinx.coroutines.delay
import com.dailyflow.domain.model.AppLimit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.dailyflow.core.ui.ConfirmDeleteDialog
import com.dailyflow.core.ui.LoadingView
import com.dailyflow.core.ui.MessageView
import com.dailyflow.core.ui.ScreenScaffold
import com.dailyflow.core.ui.UiState
import com.dailyflow.core.ui.formatMinutes

/** The two internal tabs of the combined digital-wellbeing screen. */
enum class WellbeingTab(@StringRes val label: Int) {
    Limits(R.string.tab_limits),
    Routines(R.string.tab_routines),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLimitsScreen(
    onAddLimit: () -> Unit,
    onEditLimit: (Long) -> Unit,
    onAddRoutine: () -> Unit,
    onEditRoutine: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    tabRequest: WellbeingTab? = null,
    onTabRequestHandled: () -> Unit = {},
    viewModel: AppLimitsViewModel = hiltViewModel(),
) {
    // Usage grows while the user is in other apps: refresh on return, and every 15 s while this screen is visible.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refresh() }
    LaunchedEffect(Unit) { while (true) { delay(15_000); viewModel.refresh() } }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<AppLimitItem?>(null) }
    var tab by rememberSaveable { mutableStateOf(WellbeingTab.Limits) }

    // e.g. Home's "View all routines" asks for the Routines tab.
    LaunchedEffect(tabRequest) {
        tabRequest?.let { tab = it; onTabRequestHandled() }
    }
    LaunchedEffect(state.userMessage) {
        state.userMessage?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = if (tab == WellbeingTab.Limits) onAddLimit else onAddRoutine,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(stringResource(if (tab == WellbeingTab.Limits) R.string.limits_add else R.string.routines_add)) },
            )
        },
    ) { padding ->
        ScreenScaffold(stringResource(R.string.nav_app_limits), stringResource(R.string.wellbeing_subtitle), Modifier.padding(padding)) {
            Column(Modifier.fillMaxSize()) {
                TabSelector(tab, { tab = it }, Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs))
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                    modifier = Modifier.weight(1f),
                    label = "wellbeing-tab",
                ) { current ->
                    when (current) {
                        WellbeingTab.Routines -> RoutinesContent(onEditRoutine, snackbar)
                        WellbeingTab.Limits -> Column(Modifier.fillMaxSize()) {
                            if (!state.accessReady) {
                                AccessBanner(onOpenSettings, Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs))
                            }
                            Box(Modifier.weight(1f)) {
                                when (val s = state.list) {
                                    UiState.Loading -> LoadingView()
                                    // Bottom padding keeps the message clear of the Add limit button.
                                    UiState.Empty -> MessageView(
                                        Icons.Outlined.HourglassEmpty,
                                        stringResource(R.string.limits_empty_title),
                                        stringResource(R.string.limits_empty_message),
                                        Modifier.padding(bottom = 96.dp),
                                    )
                                    is UiState.Error -> MessageView(
                                        Icons.Outlined.ErrorOutline, stringResource(R.string.error_title), s.message,
                                        Modifier.padding(bottom = 96.dp), isError = true,
                                    )
                                    is UiState.Content -> LimitList(s.data, onEditLimit, viewModel::setEnabled, onDelete = { pendingDelete = it })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.limit_delete_title),
            message = stringResource(R.string.limit_delete_message, item.label),
            onConfirm = { viewModel.delete(item.limit.id); pendingDelete = null },
            onDismiss = { pendingDelete = null },
        )
    }
}

/** Segmented selector; the selected segment is Electric Violet (colorScheme.primary). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabSelector(selected: WellbeingTab, onSelect: (WellbeingTab) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        WellbeingTab.entries.forEachIndexed { index, tab ->
            SegmentedButton(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                shape = SegmentedButtonDefaults.itemShape(index, WellbeingTab.entries.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primary,
                    activeContentColor = MaterialTheme.colorScheme.onPrimary,
                    activeBorderColor = MaterialTheme.colorScheme.primary,
                    inactiveContainerColor = MaterialTheme.colorScheme.background,
                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                icon = {},
            ) { Text(stringResource(tab.label), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun LimitList(
    items: List<AppLimitItem>,
    onEdit: (Long) -> Unit,
    onToggle: (com.dailyflow.domain.model.AppLimit, Boolean) -> Unit,
    onDelete: (AppLimitItem) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        items(items, key = { it.limit.id }) { item ->
            Card(Modifier.fillMaxWidth().clickable { onEdit(item.limit.id) }) {
                Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(item.limit.packageName)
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
                        item.usedMinutes?.let { used -> UsageProgress(used, item.limit) }
                    }
                    Switch(checked = item.limit.enabled, onCheckedChange = { onToggle(item.limit, it) })
                    IconButton(onClick = { onDelete(item) }) {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.action_delete))
                    }
                }
            }
        }
    }
}

/** Today's usage against the limit: sage while comfortable, coral from the warning threshold, red once exceeded. */
@Composable
private fun UsageProgress(usedMinutes: Int, limit: AppLimit) {
    val fraction = (usedMinutes.toFloat() / limit.dailyLimitMinutes).coerceIn(0f, 1f)
    val color = when {
        usedMinutes >= limit.dailyLimitMinutes -> MaterialTheme.colorScheme.error
        usedMinutes * 100 >= limit.dailyLimitMinutes * limit.warningThresholdPercent -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.tertiary
    }
    Column(Modifier.padding(top = 6.dp)) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = color,
            trackColor = MaterialTheme.colorScheme.surface,
        )
        val remaining = limit.dailyLimitMinutes - usedMinutes
        Text(
            stringResource(R.string.limit_usage, usedMinutes, limit.dailyLimitMinutes) + " · " +
                if (remaining > 0) stringResource(R.string.limit_remaining, remaining.formatMinutes()) else stringResource(R.string.limit_exceeded),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Limits only work with Usage access + overlay access; say so plainly instead of showing limits that do nothing. */
@Composable
private fun AccessBanner(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(Modifier.padding(Spacing.md)) {
            Text(stringResource(R.string.limits_need_access), style = MaterialTheme.typography.bodyMedium)
            TextButton(
                onClick = onOpenSettings,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer),
            ) { Text(stringResource(R.string.limits_need_access_action), style = MaterialTheme.typography.labelLarge) }
        }
    }
}
