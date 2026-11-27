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
import androidx.compose.material3.TextButton
import com.dailyflow.core.ui.AccessKind
import com.dailyflow.domain.model.MonitoringReadiness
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

    // After one denial Android may show no dialog again, so the next tap goes to the app's notification settings.
    var notifDenied by remember { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifDenied = !it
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
                    PermissionsSection(r) { kind ->
                        if (kind == AccessKind.Notifications && !kind.isGranted(r) &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifDenied
                        ) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            open(kind.openSystemSettings(context))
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

/** Compact status list. The full explanation lives in first-launch onboarding; here users only re-open system screens. */
@Composable
private fun PermissionsSection(readiness: MonitoringReadiness, onManage: (AccessKind) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(R.string.perm_section_title), style = MaterialTheme.typography.titleMedium)
            AccessKind.applicableEntries.forEach { kind ->
                val granted = kind.isGranted(readiness)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(kind.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f).padding(horizontal = Spacing.md)) {
                        Text(stringResource(kind.title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(if (granted) R.string.access_granted else R.string.perm_not_granted),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (granted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        )
                    }
                    TextButton(onClick = { onManage(kind) }) {
                        Text(stringResource(if (granted) R.string.perm_manage else R.string.access_allow))
                    }
                }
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
