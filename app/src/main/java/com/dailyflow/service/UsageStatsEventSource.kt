package com.dailyflow.service

import android.annotation.SuppressLint
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.dailyflow.domain.repository.ForegroundEvent
import com.dailyflow.domain.repository.ForegroundEventSource
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Reads activity resume/pause events from UsageStatsManager (requires the Usage Access special
 * permission). Note: without that permission Android returns an empty log instead of throwing, so
 * the permission must be checked separately (see AndroidSystemAccessChecker).
 */
class UsageStatsEventSource @Inject constructor(
    @ApplicationContext context: Context,
) : ForegroundEventSource {

    private val usageStats = context.getSystemService(UsageStatsManager::class.java)

    // ACTIVITY_RESUMED/PAUSED were added in API 29 but have the same values (1, 2) as the
    // MOVE_TO_FOREGROUND/MOVE_TO_BACKGROUND events that API 26-28 report, so they work on all our API levels.
    @SuppressLint("InlinedApi")
    override fun query(fromMs: Long, toMs: Long): List<ForegroundEvent> {
        val events = usageStats.queryEvents(fromMs, toMs) ?: return emptyList()
        val event = UsageEvents.Event()
        val out = ArrayList<ForegroundEvent>()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> out += ForegroundEvent.Resumed(event.timeStamp, pkg, event.className)
                UsageEvents.Event.ACTIVITY_PAUSED -> out += ForegroundEvent.Paused(event.timeStamp, pkg, event.className)
            }
        }
        return out
    }
}
