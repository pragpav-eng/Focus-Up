package com.dailyflow.feature.tasks

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dailyflow.R
import com.dailyflow.domain.model.TaskCategory

@StringRes
fun TaskCategory.labelRes(): Int = when (this) {
    TaskCategory.WORK -> R.string.category_work
    TaskCategory.STUDY -> R.string.category_study
    TaskCategory.HEALTH -> R.string.category_health
    TaskCategory.PERSONAL -> R.string.category_personal
    TaskCategory.HOME -> R.string.category_home
    TaskCategory.SHOPPING -> R.string.category_shopping
    TaskCategory.FINANCE -> R.string.category_finance
    TaskCategory.OTHER -> R.string.category_other
}

/** "P1".."P5" badge. Priority 1-2 use the warning colour, 3 violet, 4-5 neutral: urgency reads at a glance. */
@Composable
fun PriorityBadge(priority: Int, modifier: Modifier = Modifier) {
    val (container, content) = when (priority) {
        1, 2 -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        3 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(modifier, shape = RoundedCornerShape(50), color = container, contentColor = content) {
        Text(
            stringResource(R.string.task_priority_short, priority),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
