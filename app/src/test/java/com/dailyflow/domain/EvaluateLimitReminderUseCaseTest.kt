package com.dailyflow.domain

import com.dailyflow.domain.model.AppLimit
import com.dailyflow.domain.usecase.EvaluateLimitReminderUseCase
import com.dailyflow.domain.usecase.GetTodayUsageUseCase
import com.dailyflow.testing.FakeAppLimitRepository
import com.dailyflow.testing.FakeLimitNoticeRepository
import com.dailyflow.testing.FakeUsageRepository
import com.dailyflow.testing.MutableClock
import com.dailyflow.testing.at
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluateLimitReminderUseCaseTest {
    private val clock = MutableClock(at("2026-11-26T10:00:00Z"))
    private val limits = FakeAppLimitRepository()
    private val usage = FakeUsageRepository()
    private val notices = FakeLimitNoticeRepository()
    private val evaluate = EvaluateLimitReminderUseCase(limits, usage, notices, clock)

    private fun setLimit(minutes: Int = 60, warn: Int = 80, enabled: Boolean = true) {
        limits.limits.value = listOf(AppLimit(id = 1, packageName = "com.a", dailyLimitMinutes = minutes, warningThresholdPercent = warn, enabled = enabled))
    }
    private fun used(minutes: Int, extraMs: Long = 0) { usage.millis["com.a"] = minutes * 60_000L + extraMs }

    @Test fun `no limit, a disabled limit, or no app means no status`() = runTest {
        assertNull(evaluate.status("com.a"))
        setLimit(enabled = false); assertNull(evaluate.status("com.a"))
        setLimit(); assertNull(evaluate.status(null)); assertNull(evaluate.status("com.other"))
    }

    @Test fun `exceeded exactly at the limit, not a millisecond before`() = runTest {
        setLimit(60)
        usage.millis["com.a"] = 60 * 60_000L - 1
        assertNull(evaluate.exceeded(evaluate.status("com.a")!!))
        usage.millis["com.a"] = 60 * 60_000L
        assertNotNull(evaluate.exceeded(evaluate.status("com.a")!!))
    }

    @Test fun `exceeded lasts until local midnight`() = runTest {
        setLimit(60); used(70)
        assertEquals(at("2026-11-27T00:00:00Z"), evaluate.exceeded(evaluate.status("com.a")!!)!!.activeUntil)
    }

    @Test fun `warning appears at the threshold percentage and reports minutes used`() = runTest {
        setLimit(60, warn = 80)
        used(47, 59_000); assertNull(evaluate.warning(evaluate.status("com.a")!!))
        used(48); val w = evaluate.warning(evaluate.status("com.a")!!)!!
        assertEquals(48, w.usedMinutes)
    }

    @Test fun `warning is once per day`() = runTest {
        setLimit(60, 80); used(50)
        val w = evaluate.warning(evaluate.status("com.a")!!)!!
        evaluate.markWarned(w)
        assertNull(evaluate.warning(evaluate.status("com.a")!!))
        clock.now = at("2026-11-27T09:00:00Z")
        assertNotNull(evaluate.warning(evaluate.status("com.a")!!))
    }

    @Test fun `no warning once the limit is exceeded, that is the block's job`() = runTest {
        setLimit(60, 80); used(61)
        assertNull(evaluate.warning(evaluate.status("com.a")!!))
    }

    @Test fun `a 100 percent threshold warns exactly at the limit, where the block takes over`() = runTest {
        setLimit(10, 100); used(10)
        assertTrue(evaluate.status("com.a")!!.exceeded)
        assertNull(evaluate.warning(evaluate.status("com.a")!!))
    }

    @Test fun `status exposes remaining minutes`() = runTest {
        setLimit(60); used(45)
        assertEquals(15, evaluate.status("com.a")!!.remainingMinutes)
    }

    @Test fun `todays usage use case reports whole minutes`() = runTest {
        usage.millis["com.a"] = 125_000L
        assertEquals(mapOf("com.a" to 2, "com.b" to 0), GetTodayUsageUseCase(usage)(setOf("com.a", "com.b")))
    }
}
