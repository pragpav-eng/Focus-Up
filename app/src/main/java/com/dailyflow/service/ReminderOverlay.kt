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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.ui.viewinterop.AndroidView
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import com.dailyflow.BuildConfig
import androidx.compose.ui.Alignment
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dailyflow.core.designsystem.ElectricViolet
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
 * Full-screen black cover for an exhausted app limit (and routine block mode): header, title, message,
 * the pending tasks by priority, then "Continue anyway" (dismisses for this visit only; the limit is not
 * changed) and "Go to Home Screen". The app underneath is never touched, closed or controlled.
 */
@Composable
fun BlockOverlayContent(
    model: BlockModel,
    tasks: List<Task>,
    reaction: ReactionUi?,
    onAction: (ReminderAction) -> Unit,
) {
    DailyFlowTheme {
        Surface(
            Modifier.fillMaxSize(),
            color = OverlayBlack,
            contentColor = Color.White,
        ) {
            // safeDrawing keeps content clear of the status bar, cut-outs and the gesture/nav bar.
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 24.dp, vertical = 24.dp),
            ) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        model.header,
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 4.sp),
                        color = Color.White.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        model.title,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = Spacing.md),
                    )
                    Text(
                        model.message,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.xl),
                    )
                    if (reaction != null) {
                        ReactionPanel(reaction)
                        Spacer(Modifier.height(Spacing.md))
                    }
                    if (tasks.isNotEmpty()) {
                        GlassTaskList(tasks)
                    } else {
                        Text(
                            stringResource(R.string.block_tasks_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.6f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.md))
                // With a cat GIF on screen there is no Continue Anyway; only a failed GIF
                // brings it back, so a broken download can never trap the user.
                if (model.allowContinue && continueVisible(reaction)) {
                    Button(
                        onClick = {
                            onAction(if (model.limitBypass && reaction == null) ReminderAction.CONTINUE_ANYWAY else ReminderAction.DISMISS)
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricViolet,
                            contentColor = Color.White,
                        ),
                    ) { Text(stringResource(R.string.block_continue)) }
                }
                OutlinedButton(
                    onClick = { onAction(ReminderAction.GO_HOME) },
                    modifier = Modifier.fillMaxWidth().height(52.dp).padding(top = Spacing.sm),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Transparent, contentColor = Color.White),
                ) { Text(stringResource(R.string.block_go_home)) }
                if (model.allowSnooze) {
                    TextButton(
                        onClick = { onAction(ReminderAction.REMIND_LATER) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.7f)),
                    ) { Text(stringResource(R.string.block_remind_later)) }
                }
            }
        }
    }
}

private val OverlayBlack = Color(0xFF080808)

private val REACTION_HEIGHT = 300.dp

/** State of the cat GIF shown once the free "Continue Anyway" has been used. */
sealed interface ReactionUi {
    data object Loading : ReactionUi
    data class Loaded(val drawable: Drawable) : ReactionUi
    /** The GIF could not be decoded (or Android < 9): Continue Anyway is offered so the user is never trapped. */
    data object Failed : ReactionUi
}

/** "Continue Anyway" is shown only without a reaction (the one free bypass), or if the GIF could not be loaded. */
internal fun continueVisible(reaction: ReactionUi?): Boolean = reaction == null || reaction == ReactionUi.Failed

@Composable
private fun ReactionPanel(reaction: ReactionUi) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().height(REACTION_HEIGHT).clip(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            when (reaction) {
                ReactionUi.Loading -> CircularProgressIndicator(Modifier.size(28.dp), color = ElectricViolet)
                ReactionUi.Failed -> Text(
                    stringResource(R.string.reaction_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
                is ReactionUi.Loaded -> AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setImageDrawable(reaction.drawable)
                            (reaction.drawable as? Animatable)?.start()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(REACTION_HEIGHT),
                )
            }
        }
    }
}

/** Texts of the full-screen block; built by the overlay manager so routines and app limits share one screen. */
data class BlockModel(
    val header: String,
    val title: String,
    val message: String,
    /** "Continue anyway": always offered for an exhausted app limit; routine blocks follow the build flavour. */
    val allowContinue: Boolean,
    /** True for an exhausted app limit: "Continue Anyway" goes through the bypass rules (free first time, then a reaction GIF). */
    val limitBypass: Boolean,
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
