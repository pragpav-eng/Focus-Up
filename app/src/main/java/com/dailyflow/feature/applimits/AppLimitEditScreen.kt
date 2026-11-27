package com.dailyflow.feature.applimits

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyflow.R
import com.dailyflow.core.designsystem.Spacing
import com.dailyflow.core.ui.AppIcon
import com.dailyflow.core.ui.ConfirmDeleteDialog
import com.dailyflow.core.ui.LoadingView
import com.dailyflow.core.ui.MessageView
import com.dailyflow.feature.apppicker.AppPickerSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLimitEditScreen(onBack: () -> Unit, viewModel: AppLimitEditViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.finished) { if (state.finished) onBack() }

    val pkg = state.packageName
    val appName = pkg?.let { state.appLabels[it] ?: it }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = { Text(stringResource(if (state.isEditing) R.string.limit_edit_title else R.string.limit_new_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (state.isEditing && state.loadError == null) {
                        IconButton(onClick = { showDeleteConfirm = true }, enabled = !state.isSaving) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> LoadingView(Modifier.padding(padding))
            state.loadError != null -> MessageView(
                Icons.Outlined.ErrorOutline, stringResource(R.string.error_title), state.loadError.orEmpty(),
                Modifier.padding(padding), isError = true,
            )
            else -> Column(
                Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Column {
                    Text(stringResource(R.string.field_app), style = MaterialTheme.typography.titleMedium)
                    OutlinedCard(
                        Modifier.fillMaxWidth().padding(top = Spacing.sm)
                            .then(if (state.isEditing) Modifier else Modifier.clickable { showPicker = true }),
                    ) {
                        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                            if (pkg != null) {
                                AppIcon(pkg, size = 32.dp)
                                Spacer(Modifier.width(Spacing.md))
                            }
                            Text(appName ?: stringResource(R.string.limit_choose_app), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    state.appError?.let {
                        Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedTextField(
                    value = state.limitText,
                    onValueChange = viewModel::onLimitChange,
                    label = { Text(stringResource(R.string.field_daily_limit)) },
                    isError = state.limitError != null,
                    supportingText = state.limitError?.let { { Text(stringResource(it)) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column {
                    Text(
                        stringResource(R.string.field_warning, state.thresholdPercent),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Slider(
                        value = state.thresholdPercent.toFloat(),
                        onValueChange = { viewModel.onThresholdChange(it.toInt()) },
                        valueRange = 1f..100f,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.field_enabled), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Switch(checked = state.enabled, onCheckedChange = viewModel::onEnabledChange)
                }
                state.saveError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                Button(onClick = viewModel::save, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth()) {
                    if (state.isSaving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showPicker) {
        AppPickerSheet(
            initialSelection = setOfNotNull(pkg),
            singleSelect = true,
            onDismiss = { showPicker = false },
            onConfirm = { selected -> selected.firstOrNull()?.let(viewModel::onAppSelected); showPicker = false },
        )
    }
    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.limit_delete_title),
            message = stringResource(R.string.limit_delete_message, appName.orEmpty()),
            onConfirm = { showDeleteConfirm = false; viewModel.delete() },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}
