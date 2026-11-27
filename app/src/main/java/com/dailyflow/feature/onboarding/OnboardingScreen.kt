package com.dailyflow.feature.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyflow.R
import com.dailyflow.core.designsystem.Spacing
import com.dailyflow.core.ui.AccessKind

/**
 * First-launch permissions screen. Statuses always come from the real system state (re-read on every resume),
 * never from "the user tapped Allow". The user is never trapped: "Skip for now" continues with limited features.
 */
@Composable
fun OnboardingScreen(onFinished: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val failedText = stringResource(R.string.access_open_failed)
    var openFailed by remember { mutableStateOf(false) }
    LaunchedEffect(openFailed) { if (openFailed) { snackbar.showSnackbar(failedText); openFailed = false } }

    // Returning from an Android settings screen resumes the activity: re-check everything.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    // Everything granted: remember that and move on, so onboarding never shows again.
    LaunchedEffect(state.allGranted) { if (state.allGranted) viewModel.finish(onFinished) }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.notificationResult(it)
    }

    fun onAllow(kind: AccessKind) {
        viewModel.allowTapped(kind)
        if (kind == AccessKind.Notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !state.notificationDenied) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (!kind.openSystemSettings(context)) {
            openFailed = true
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md, vertical = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Header()
            AccessKind.applicableEntries.forEach { kind ->
                val granted = state.granted(kind)
                PermissionCard(
                    kind = kind,
                    granted = granted,
                    // After a tap that didn't result in a grant, say what the user is missing and offer a retry.
                    showImpact = !granted && kind in state.attempted,
                    onAllow = { onAllow(kind) },
                )
            }
            Spacer(Modifier.height(Spacing.sm))
            if (state.requiredGranted) {
                Button(
                    onClick = { viewModel.finish(onFinished) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text(stringResource(R.string.onb_continue)) }
            } else {
                OutlinedButton(
                    onClick = { viewModel.finish(onFinished) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text(stringResource(R.string.onb_skip)) }
                Text(
                    stringResource(R.string.onb_skip_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Header() {
    Column(Modifier.fillMaxWidth().padding(top = Spacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(72.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(40.dp))
        }
        Text(
            stringResource(R.string.onb_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.md),
        )
        Text(
            stringResource(R.string.onb_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.sm),
        )
    }
}

@Composable
private fun PermissionCard(kind: AccessKind, granted: Boolean, showImpact: Boolean, onAllow: () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(kind.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.width(Spacing.md))
                Text(stringResource(kind.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusChip(granted)
            }
            Text(stringResource(kind.why), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedVisibility(showImpact) {
                Text(
                    stringResource(R.string.onb_denied_hint, stringResource(kind.impact)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (!granted) {
                Button(onClick = onAllow, shape = RoundedCornerShape(14.dp)) {
                    Text(stringResource(if (showImpact) R.string.onb_action_retry else R.string.onb_action_allow))
                }
            }
        }
    }
}

@Composable
private fun StatusChip(granted: Boolean) {
    val container by animateColorAsState(
        if (granted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.errorContainer, label = "chip",
    )
    Row(
        Modifier.background(container, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (granted) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onTertiary)
            Spacer(Modifier.width(4.dp))
        }
        Text(
            stringResource(if (granted) R.string.onb_status_granted else R.string.onb_status_not_granted),
            style = MaterialTheme.typography.labelMedium,
            // onTertiary / onErrorContainer are Deep Plum: 9:1 on Sage, 6.9:1 on Coral.
            color = if (granted) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}
