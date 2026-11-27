package com.dailyflow.feature.apppicker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyflow.R
import com.dailyflow.core.designsystem.Spacing
import com.dailyflow.core.ui.AppIcon
import com.dailyflow.core.ui.LoadingView
import com.dailyflow.core.ui.MessageView
import com.dailyflow.core.ui.UiState

/**
 * Reusable installed-app picker, shown as a bottom sheet. Used by routines (multi-select) and
 * app limits (single-select). The selection is returned through [onConfirm]; the caller owns it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerSheet(
    initialSelection: Set<String>,
    singleSelect: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
    viewModel: AppPickerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selection by rememberSaveable { mutableStateOf(initialSelection.toList()) }
    LaunchedEffect(Unit) { viewModel.refresh() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.fillMaxHeight(0.92f),
    ) {
        Text(
            stringResource(if (singleSelect) R.string.picker_title_single else R.string.picker_title_multi),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = Spacing.md),
        )
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            label = { Text(stringResource(R.string.picker_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
        )
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            when (val c = state.content) {
                UiState.Loading -> LoadingView()
                UiState.Empty -> MessageView(
                    Icons.Outlined.SearchOff,
                    stringResource(R.string.picker_empty_title),
                    stringResource(R.string.picker_empty_message),
                )
                is UiState.Error -> MessageView(
                    Icons.Outlined.ErrorOutline, stringResource(R.string.error_title), c.message, isError = true,
                )
                is UiState.Content -> LazyColumn {
                    items(c.data, key = { it.packageName }) { app ->
                        val checked = app.packageName in selection
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    if (singleSelect) {
                                        onConfirm(setOf(app.packageName))
                                    } else {
                                        selection = if (checked) selection - app.packageName else selection + app.packageName
                                    }
                                }
                                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(app.packageName)
                            Spacer(Modifier.width(Spacing.md))
                            Text(
                                app.label,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                            if (singleSelect) {
                                RadioButton(selected = checked, onClick = null)
                            } else {
                                Checkbox(checked = checked, onCheckedChange = null)
                            }
                        }
                    }
                }
            }
        }
        if (!singleSelect) {
            Button(
                onClick = { onConfirm(selection.toSet()) },
                modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            ) { Text(stringResource(R.string.picker_done, selection.size)) }
        }
    }
}
