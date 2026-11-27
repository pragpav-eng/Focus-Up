package com.dailyflow.domain.model

import java.time.Instant

/** Basic task categories. Stored by name, so new ones can be added without a migration. */
enum class TaskCategory { WORK, STUDY, HEALTH, PERSONAL, HOME, SHOPPING, FINANCE, OTHER }

/** Coarse urgency shown on the limit screen: stored priorities 1-2 are HIGH, 3 MEDIUM, 4-5 LOW. */
enum class PriorityLevel {
    HIGH, MEDIUM, LOW;

    companion object {
        fun of(priority: Int): PriorityLevel = when {
            priority <= 2 -> HIGH
            priority == 3 -> MEDIUM
            else -> LOW
        }
    }
}

/**
 * A to-do / note item. [priority] is 1..5 where 1 is the MOST important.
 * Lists show pending tasks first, ordered by priority, then by creation time.
 */
data class Task(
    val id: Long = 0,
    val title: String,
    val note: String = "",
    val category: TaskCategory = TaskCategory.OTHER,
    val priority: Int = DEFAULT_PRIORITY,
    val done: Boolean = false,
    val createdAt: Instant = Instant.EPOCH,
) {
    companion object {
        const val MIN_PRIORITY = 1
        const val MAX_PRIORITY = 5
        const val DEFAULT_PRIORITY = 3

        /** Pending before done, then priority 1 first, then oldest first. */
        val DISPLAY_ORDER: Comparator<Task> =
            compareBy<Task> { it.done }.thenBy { it.priority }.thenBy { it.createdAt }.thenBy { it.id }
    }
}
