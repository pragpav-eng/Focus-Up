package com.dailyflow.service

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.dailyflow.domain.model.Task
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import com.dailyflow.BuildConfig
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dailyflow.R
import com.dailyflow.core.designsystem.DailyFlowTheme
import com.dailyflow.core.designsystem.Spacing
import com.dailyflow.core.ui.formatMinutes
import com.dailyflow.core.ui.formatShort
import com.dailyflow.domain.model.ReminderAction
import com.dailyflow.domain.model.ReminderCandidate

/** Pure UI of the floating reminder; hosted in a ComposeView by [OverlayManager]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderOverlayContent(candidate: ReminderCandidate, onAction: (ReminderAction) -> Unit) {
    DailyFlowTheme {
        Card(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.overlay_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(candidate.routine.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                if (candidate.routine.description.isNotBlank()) {
                    Text(
                        candidate.routine.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    stringResource(
                        R.string.overlay_schedule,
                        candidate.routine.scheduledTime.formatShort(),
                        candidate.routine.durationMinutes.formatMinutes(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm, androidx.compose.ui.Alignment.End),
                ) {
                    TextButton(onClick = { onAction(ReminderAction.DISMISS) }) { Text(stringResource(R.string.overlay_dismiss)) }
                    TextButton(onClick = { onAction(ReminderAction.REMIND_LATER) }) { Text(stringResource(R.string.overlay_remind_later)) }
                    Button(onClick = { onAction(ReminderAction.START_TASK) }) { Text(stringResource(R.string.overlay_start_task)) }
                }
            }
        }
    }
}

/**
 * Full-screen "time to focus" cover. Strict by design: go to the home screen or snooze it for 10 minutes.
 * Development builds (BuildConfig.ALLOW_CONTINUE_ANYWAY) also show "Continue anyway" after a 10 s countdown;
 * it only hides the block for the current visit, the blockade returns when the app is reopened.
 */
@Composable
fun BlockOverlayContent(model: BlockModel, tasks: List<Task>, onAction: (ReminderAction) -> Unit) {
    DailyFlowTheme {
        var secondsLeft by remember { mutableIntStateOf(CONTINUE_DELAY_SECONDS) }
        LaunchedEffect(Unit) {
            while (secondsLeft > 0) {
                delay(1_000)
                secondsLeft--
            }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.primary) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 48.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(model.header, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
                Text(
                    model.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Spacing.sm),
                )
                if (model.description.isNotBlank()) {
                    Text(
                        model.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = Spacing.sm),
                    )
                }
                Text(
                    model.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.md),
                )
                if (tasks.isNotEmpty()) {
                    Text(
                        stringResource(R.string.block_tasks_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.align(Alignment.Start).padding(bottom = Spacing.sm),
                    )
                    GlassTaskList(tasks)
                } else {
                    Text(
                        stringResource(R.string.block_tasks_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Spacer(Modifier.height(Spacing.lg))
                Button(
                    onClick = { onAction(ReminderAction.GO_HOME) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                    ),
                ) { Text(stringResource(R.string.block_go_home)) }
                if (model.allowSnooze) {
                    OutlinedButton(
                        onClick = { onAction(ReminderAction.REMIND_LATER) },
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary),
                    ) { Text(stringResource(R.string.block_remind_later)) }
                }
                if (BuildConfig.ALLOW_CONTINUE_ANYWAY) {
                    TextButton(
                        onClick = { onAction(ReminderAction.DISMISS) },
                        enabled = secondsLeft == 0,
                        modifier = Modifier.padding(top = Spacing.sm),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
                        ),
                    ) {
                        Text(
                            if (secondsLeft > 0) stringResource(R.string.block_continue_wait, secondsLeft)
                            else stringResource(R.string.block_continue),
                        )
                    }
                }
            }
        }
    }
}

private const val CONTINUE_DELAY_SECONDS = 10

/** Texts of the full-screen block; built by the overlay manager so routines and app limits share one screen. */
data class BlockModel(
    val header: String,
    val title: String,
    val description: String,
    val detail: String,
    /** "Remind me in 10 minutes": offered for routines, not for an exhausted app limit. */
    val allowSnooze: Boolean,
)

/** Small card for an app limit's warning threshold. One button; the card goes away, the app stays usable. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LimitWarningContent(title: String, detail: String, onAction: (ReminderAction) -> Unit) {
    DailyFlowTheme {
        Card(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.limit_warn_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm, androidx.compose.ui.Alignment.End)) {
                    Button(onClick = { onAction(ReminderAction.DISMISS) }) { Text(stringResource(R.string.limit_warn_ok)) }
                }
            }
        }
    }
}
