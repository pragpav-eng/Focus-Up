package com.dailyflow.service

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.dailyflow.feature.tasks.labelRes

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

/**
 * The pending tasks, most important first, as frosted-glass rows: no card behind the list, only a
 * translucent sheen and a light edge per row, tinted by the screen's foreground colour so it works in
 * light and dark. When there are more than three, the panel scrolls and fades out at the bottom edge.
 *
 * (A true see-through blur of the app underneath is not possible here: the block screen is opaque by
 * design, and Compose cannot blur what is behind its own window.)
 */
@Composable
fun GlassTaskList(tasks: List<Task>, modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.onPrimary
    val shape = RoundedCornerShape(18.dp)
    val scrolls = tasks.size > GlassListSpec.FullRows
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .height(GlassListSpec.height(tasks.size))
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (scrolls) {
                    // Soft fade of the peeking row at the bottom edge.
                    drawRect(
                        brush = Brush.verticalGradient(0f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent),
                        blendMode = BlendMode.DstIn,
                    )
                }
            },
        verticalArrangement = Arrangement.spacedBy(GlassListSpec.Gap),
        userScrollEnabled = scrolls,
    ) {
        items(tasks, key = { it.id }) { task ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(GlassListSpec.RowHeight)
                    .clip(shape)
                    .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.07f))))
                    .border(1.dp, Brush.linearGradient(listOf(tint.copy(alpha = 0.55f), tint.copy(alpha = 0.12f))), shape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(R.string.task_priority_short, task.priority),
                    style = MaterialTheme.typography.labelLarge,
                    color = tint,
                    modifier = Modifier
                        .border(1.dp, tint.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        task.title, style = MaterialTheme.typography.titleMedium, color = tint,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(task.category.labelRes()),
                        style = MaterialTheme.typography.labelMedium, color = tint.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}
