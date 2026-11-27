package com.dailyflow.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyflow.R
import com.dailyflow.core.designsystem.Spacing
import com.dailyflow.core.ui.ScreenScaffold
import com.dailyflow.core.ui.SystemSettings
import com.dailyflow.service.DfLog
import kotlinx.coroutines.launch

private enum class Importance { Required, Recommended, Optional }

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var openFailed by remember { mutableStateOf(false) }
    val failedText = stringResource(R.string.access_open_failed)
    val noLogText = stringResource(R.string.diag_empty)
    val scope = rememberCoroutineScope()

    // Accesses are granted in system screens, so re-check every time we come back.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refresh() }
    LaunchedEffect(openFailed) { if (openFailed) { snackbar.showSnackbar(failedText); openFailed = false } }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refresh()
    }
    fun open(ok: Boolean) { if (!ok) openFailed = true }

    val r = state.readiness
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        ScreenScaffold(stringResource(R.string.nav_settings), stringResource(R.string.settings_subtitle), Modifier.padding(padding)) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                item { StatusCard(r.canMonitor, state.monitoringRunning) }
                item {
                    AccessCard(
                        stringResource(R.string.access_usage_title), stringResource(R.string.access_usage_text),
                        r.usageAccess, Importance.Required, stringResource(R.string.access_open_settings),
                    ) { open(SystemSettings.launchUsageAccess(context)) }
                }
                item {
                    AccessCard(
                        stringResource(R.string.access_overlay_title), stringResource(R.string.access_overlay_text),
                        r.overlay, Importance.Required, stringResource(R.string.access_open_settings),
                    ) { open(SystemSettings.launch(context, SystemSettings.overlay(context))) }
                }
                item {
                    AccessCard(
                        stringResource(R.string.access_notif_title), stringResource(R.string.access_notif_text),
                        r.notifications, Importance.Recommended, stringResource(R.string.access_allow),
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            // If the user already denied twice, the system shows no dialog; fall back to app settings.
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            open(SystemSettings.launch(context, SystemSettings.appNotifications(context)))
                        }
                    }
                }
                item {
                    ActionCard(
                        stringResource(R.string.diag_title), stringResource(R.string.diag_text),
                        listOf(
                            stringResource(R.string.diag_share) to {
                                val intent = DfLog.shareIntent(context)
                                if (intent == null) {
                                    scope.launch { snackbar.showSnackbar(noLogText) }
                                } else {
                                    open(SystemSettings.launch(context, intent))
                                }
                            },
                            stringResource(R.string.diag_clear) to { DfLog.clear(context) },
                        ),
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    item {
                        AccessCard(
                            stringResource(R.string.access_exact_title), stringResource(R.string.access_exact_text),
                            r.exactAlarms, Importance.Recommended, stringResource(R.string.access_open_settings),
                        ) { open(SystemSettings.launch(context, SystemSettings.exactAlarm(context))) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(canMonitor: Boolean, running: Boolean) {
    val container = if (canMonitor) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer
    val content = if (canMonitor) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = container, contentColor = content)) {
        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Icon(if (canMonitor) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber, contentDescription = null)
            Column {
                Text(
                    stringResource(if (!canMonitor) R.string.settings_status_off else if (running) R.string.settings_status_running else R.string.settings_status_ready),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(if (!canMonitor) R.string.settings_status_off_text else if (running) R.string.settings_status_ready_text else R.string.settings_status_idle),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun AccessCard(
    title: String,
    description: String,
    granted: Boolean,
    importance: Importance,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                val label = when {
                    granted -> stringResource(R.string.access_granted)
                    importance == Importance.Required -> stringResource(R.string.access_required)
                    importance == Importance.Recommended -> stringResource(R.string.access_recommended)
                    else -> stringResource(R.string.access_optional)
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (granted) MaterialTheme.colorScheme.secondary
                    else if (importance == Importance.Required) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!granted) {
                Button(onClick = onAction, modifier = Modifier.padding(top = Spacing.sm)) { Text(actionLabel) }
            }
        }
    }
}

@Composable
private fun ActionCard(
    title: String,
    description: String,
    actions: List<Pair<String, () -> Unit>>,
    extra: @Composable () -> Unit = {},
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            extra()
            Row(Modifier.padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                actions.forEachIndexed { index, (label, onClick) ->
                    if (index == 0) Button(onClick = onClick) { Text(label) }
                    else androidx.compose.material3.OutlinedButton(onClick = onClick) { Text(label) }
                }
            }
        }
    }
}
