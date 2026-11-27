package com.dailyflow.feature.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalConfiguration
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
import com.dailyflow.core.ui.TimePickerDialog
import com.dailyflow.core.ui.formatShort
import com.dailyflow.feature.apppicker.AppPickerSheet
import java.time.DayOfWeek
import java.time.format.TextStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoutineEditScreen(onBack: () -> Unit, viewModel: RoutineEditViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var showAppPicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.finished) { if (state.finished) onBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // Insets are consumed once by the root Scaffold in DailyFlowApp.
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = {
                    Text(stringResource(if (state.isEditing) R.string.routine_edit_title else R.string.routine_new_title))
                },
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
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::onTitleChange,
                    label = { Text(stringResource(R.string.field_title)) },
                    isError = state.titleError != null,
                    supportingText = state.titleError?.let { { Text(stringResource(it)) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.description,
                    onValueChange = viewModel::onDescriptionChange,
                    label = { Text(stringResource(R.string.field_description)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = { showTimePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.field_time, state.time.formatShort()))
                }
                OutlinedTextField(
                    value = state.durationText,
                    onValueChange = viewModel::onDurationChange,
                    label = { Text(stringResource(R.string.field_duration)) },
                    isError = state.durationError != null,
                    supportingText = state.durationError?.let { { Text(stringResource(it)) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Column {
                    Text(stringResource(R.string.field_repeat), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        DayOfWeek.entries.forEach { day ->
                            FilterChip(
                                selected = day in state.repeatDays,
                                onClick = { viewModel.onDayToggle(day) },
                                label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                            )
                        }
                    }
                    state.daysError?.let {
                        Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.field_enabled), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Switch(checked = state.enabled, onCheckedChange = viewModel::onEnabledChange)
                }

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.field_block), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Switch(checked = state.blockMode, onCheckedChange = viewModel::onBlockModeChange)
                    }
                    Text(stringResource(R.string.field_block_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(stringResource(R.string.field_apps), style = MaterialTheme.typography.titleMedium)
                    state.selectedPackages.sorted().forEach { pkg ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(pkg, size = 32.dp)
                            Spacer(Modifier.width(Spacing.sm))
                            Text(state.appLabels[pkg] ?: pkg, Modifier.weight(1f), maxLines = 1)
                            IconButton(onClick = { viewModel.onRemoveApp(pkg) }) {
                                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_remove))
                            }
                        }
                    }
                    OutlinedButton(onClick = { showAppPicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.routine_choose_apps))
                    }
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

    if (showTimePicker) {
        TimePickerDialog(
            initial = state.time,
            onDismiss = { showTimePicker = false },
            onConfirm = { viewModel.onTimeChange(it); showTimePicker = false },
        )
    }
    if (showAppPicker) {
        AppPickerSheet(
            initialSelection = state.selectedPackages,
            singleSelect = false,
            onDismiss = { showAppPicker = false },
            onConfirm = { viewModel.onAppsSelected(it); showAppPicker = false },
        )
    }
    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.routine_delete_title),
            message = stringResource(R.string.routine_delete_message, state.title),
            onConfirm = { showDeleteConfirm = false; viewModel.delete() },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}
