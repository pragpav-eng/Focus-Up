package com.dailyflow.service

import com.dailyflow.domain.repository.ForegroundEvent.Paused
import com.dailyflow.domain.repository.ForegroundEvent.Resumed
import com.dailyflow.testing.FakeForegroundEventSource
import com.dailyflow.testing.at
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class AppUsageMonitorTest {
    private val source = FakeForegroundEventSource()
    private val t0 = at("2026-11-26T10:00:00Z").toEpochMilli()

    /** Clock driven by the test scheduler's virtual time. */
    private fun TestScope.clock(): Clock = object : Clock() {
        override fun instant(): Instant = Instant.ofEpochMilli(t0 + testScheduler.currentTime)
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: java.time.ZoneId?) = this
    }

    private fun TestScope.collect(
        polling: () -> Boolean = { true },
    ): MutableList<String?> {
        val out = mutableListOf<String?>()
        AppUsageMonitor(source, clock()).foregroundApps(isPollingEnabled = polling)
            .onEach { out += it }.launchIn(backgroundScope)
        runCurrent()
        return out
    }

    @Test fun `finds an app that was already in front before monitoring began`() = runTest {
        source.events += Resumed(t0 - 20 * 60_000, "com.insta", "Main") // 20 min ago, no later event
        assertEquals(listOf<String?>("com.insta"), collect())
    }

    @Test fun `app that was paused before monitoring began is not foreground`() = runTest {
        source.events += Resumed(t0 - 60_000, "com.insta", "Main")
        source.events += Paused(t0 - 30_000, "com.insta", "Main")
        assertEquals(listOf<String?>(null), collect())
    }

    @Test fun `reports a switch to another app on the next poll`() = runTest {
        val out = collect()
        source.events += Resumed(t0 + 500, "com.insta", "Main")
        advanceTimeBy(AppUsageMonitor.POLL_INTERVAL_MS + 1); runCurrent()
        source.events += Paused(t0 + 3_000, "com.insta", "Main")
        source.events += Resumed(t0 + 3_001, "com.tube", "Main")
        advanceTimeBy(AppUsageMonitor.POLL_INTERVAL_MS); runCurrent()
        assertEquals(listOf<String?>(null, "com.insta", "com.tube"), out)
    }

    @Test fun `moving between two activities of the same app does not look like leaving it`() = runTest {
        source.events += Resumed(t0 - 5_000, "com.insta", "Feed")
        // Opening Reels: new activity resumes BEFORE the old one reports paused.
        source.events += Resumed(t0 - 2_000, "com.insta", "Reels")
        source.events += Paused(t0 - 1_999, "com.insta", "Feed")
        assertEquals(listOf<String?>("com.insta"), collect())
    }

    @Test fun `unchanged foreground is not re-emitted`() = runTest {
        source.events += Resumed(t0 - 1_000, "com.insta", "Main")
        val out = collect()
        advanceTimeBy(AppUsageMonitor.POLL_INTERVAL_MS * 5); runCurrent()
        assertEquals(1, out.size)
    }

    @Test fun `polling is gentle - about one query per interval, only the delta`() = runTest {
        collect()
        advanceTimeBy(AppUsageMonitor.POLL_INTERVAL_MS * 10); runCurrent()
        assertTrue("queries=${source.queries.size}", source.queries.size in 10..12)
        // Each query starts where the previous ended (no overlapping re-reads).
        source.queries.zipWithNext().forEach { (a, b) -> assertEquals(a.second, b.first) }
    }

    @Test fun `no queries while the screen is off, and it catches up afterwards`() = runTest {
        var screenOn = false
        val out = collect { screenOn }
        advanceTimeBy(30_000); runCurrent()
        assertTrue("queried while off: ${source.queries}", source.queries.isEmpty())

        source.events += Resumed(t0 + 10_000, "com.insta", "Main") // happened while off
        screenOn = true
        advanceTimeBy(AppUsageMonitor.IDLE_INTERVAL_MS + 1); runCurrent()
        assertEquals("com.insta", out.last())
    }
}
