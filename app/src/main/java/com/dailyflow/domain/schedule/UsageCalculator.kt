package com.dailyflow.domain.schedule

import com.dailyflow.domain.repository.ForegroundEvent
import java.time.Instant

/**
 * Turns the OS resume/pause event log into foreground time per app.
 *
 * An app counts as "in front" while at least one of its activities is resumed, so moving between two
 * activities of the same app does not split or double-count. Events before [from] only establish what
 * was already open at [from]; time is counted only inside [from, to]. An app still open at [to] is
 * counted up to [to].
 */
object UsageCalculator {
    fun foregroundMillis(events: List<ForegroundEvent>, packages: Set<String>, from: Instant, to: Instant): Map<String, Long> {
        val fromMs = from.toEpochMilli()
        val toMs = to.toEpochMilli()
        val open = HashMap<String, MutableSet<String>>()    // package -> resumed activity classes
        val since = HashMap<String, Long>()                  // package -> when it came to the front
        val total = HashMap<String, Long>()

        fun close(pkg: String, atMs: Long) {
            val start = since.remove(pkg) ?: return
            val s = maxOf(start, fromMs)
            val e = minOf(atMs, toMs)
            if (e > s) total[pkg] = (total[pkg] ?: 0L) + (e - s)
        }

        for (e in events.sortedBy { it.timeMs }) {
            if (e.timeMs > toMs) break
            val pkg = e.packageName
            if (pkg !in packages) continue
            val activities = open.getOrPut(pkg) { linkedSetOf() }
            val cls = e.className.orEmpty()
            when (e) {
                is ForegroundEvent.Resumed -> {
                    if (activities.isEmpty()) since[pkg] = e.timeMs
                    activities.add(cls)
                }
                is ForegroundEvent.Paused -> {
                    activities.remove(cls)
                    if (activities.isEmpty()) close(pkg, e.timeMs)
                }
            }
        }
        for (pkg in since.keys.toList()) close(pkg, toMs)
        return packages.associateWith { total[it] ?: 0L }
    }
}
