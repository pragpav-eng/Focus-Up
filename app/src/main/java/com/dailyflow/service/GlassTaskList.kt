package com.dailyflow.service

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dailyflow.R
import com.dailyflow.domain.model.Task
import com.dailyflow.core.designsystem.DeepPlum
import com.dailyflow.core.designsystem.MutedSage
import com.dailyflow.core.designsystem.SoftCoral
import com.dailyflow.domain.model.PriorityLevel

/** Geometry of the task panel: a fixed-height window onto the list. */
object GlassListSpec {
    val RowHeight = 60.dp
    val Gap = 8.dp
    const val FullRows = 3

    /**
     * Up to [FullRows] tasks fit exactly. With more, the window is [FullRows] rows plus HALF of the next one,
     * so the 4th task visibly peeks out and invites a scroll. Never taller than that.
     */
    fun height(taskCount: Int): Dp = when {
        taskCount <= 0 -> 0.dp
        taskCount <= FullRows -> RowHeight * taskCount + Gap * (taskCount - 1)
        else -> RowHeight * FullRows + Gap * FullRows + RowHeight * 0.5f
    }
}

/** Muted warm yellow for MEDIUM priority (no brand colour fits; kept soft so it is not neon). */
private val MutedYellow = Color(0xFFE3C878)

private fun PriorityLevel.color(): Color = when (this) {
    PriorityLevel.HIGH -> SoftCoral
    PriorityLevel.MEDIUM -> MutedYellow
    PriorityLevel.LOW -> MutedSage
}

private fun PriorityLevel.labelRes(): Int = when (this) {
    PriorityLevel.HIGH -> R.string.priority_high
    PriorityLevel.MEDIUM -> R.string.priority_medium
    PriorityLevel.LOW -> R.string.priority_low
}

/**
 * The pending tasks as minimal numbered rows on the black limit screen. [tasks] must already be in
 * display order (HIGH first). More than three scroll, with the next row peeking and fading at the bottom.
 */
@Composable
fun GlassTaskList(tasks: List<Task>, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    val scrolls = tasks.size > GlassListSpec.FullRows
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .height(GlassListSpec.height(tasks.size))
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (scrolls) {
                    drawRect(
                        brush = Brush.verticalGradient(0f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent),
                        blendMode = BlendMode.DstIn,
                    )
                }
            },
        verticalArrangement = Arrangement.spacedBy(GlassListSpec.Gap),
        userScrollEnabled = scrolls,
    ) {
        itemsIndexed(tasks, key = { _, t -> t.id }) { index, task ->
            val level = PriorityLevel.of(task.priority)
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(GlassListSpec.RowHeight)
                    .clip(shape)
                    .background(DeepPlum)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("${index + 1}", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.5f))
                Text(
                    task.title, style = MaterialTheme.typography.titleMedium, color = Color.White,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Text(stringResource(level.labelRes()), style = MaterialTheme.typography.labelMedium, color = level.color())
            }
        }
    }
}
