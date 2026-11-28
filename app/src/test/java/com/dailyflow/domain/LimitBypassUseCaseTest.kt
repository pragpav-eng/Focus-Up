package com.dailyflow.domain

import com.dailyflow.domain.usecase.ContinueOutcome
import com.dailyflow.domain.usecase.LimitBypassUseCase
import com.dailyflow.testing.FakeBypassRepository
import com.dailyflow.testing.MutableClock
import com.dailyflow.testing.at
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LimitBypassUseCaseTest {
    private val clock = MutableClock(at("2026-11-26T10:00:00Z"))
    private val repo = FakeBypassRepository()
    private fun useCase() = LimitBypassUseCase(repo, clock)

    @Test fun `first Continue dismisses with a cooldown, second shows a GIF without a cooldown, later ones dismiss again`() = runTest {
        val u = useCase()
        assertFalse(u.gifMode("a"))
        assertEquals(ContinueOutcome.Dismiss, u.continueAnyway("a"))
        assertTrue(u.isCoolingDown("a"))
        assertFalse("still before the GIF stage", u.gifMode("a"))

        clock.now = clock.now.plusSeconds(61)
        assertEquals(ContinueOutcome.ShowGif(0), u.continueAnyway("a"))
        assertTrue("GIF stage reached", u.gifMode("a"))
        assertFalse("no cooldown, so reopening cannot skip the GIF overlay", u.isCoolingDown("a"))
        assertFalse("other apps unaffected", u.gifMode("b"))
    }

    @Test fun `GIFs loop in order through all nine and start over`() = runTest {
        val u = useCase()
        assertEquals((0..8).toList() + (0..3).toList(), (1..13).map { u.nextReaction() })
    }

    @Test fun `a dismiss after a failed GIF starts a fresh one-minute cooldown`() = runTest {
        val u = useCase()
        u.continueAnyway("a"); clock.now = clock.now.plusSeconds(61); u.continueAnyway("a")
        assertFalse(u.isCoolingDown("a"))
        u.dismissAfterFailure("a")
        assertTrue(u.isCoolingDown("a"))
        clock.now = clock.now.plusSeconds(59); assertTrue(u.isCoolingDown("a"))
        clock.now = clock.now.plusSeconds(2); assertFalse(u.isCoolingDown("a"))
    }

    @Test fun `count, cooldown and loop position survive a restart (new use case over the same store)`() = runTest {
        useCase().continueAnyway("a")
        val restarted = useCase()
        assertTrue("cooldown persisted", restarted.isCoolingDown("a"))
        clock.now = clock.now.plusSeconds(61)
        assertEquals("count persisted: second tap is the GIF stage", ContinueOutcome.ShowGif(0), restarted.continueAnyway("a"))
        assertEquals("loop continues where it left off", 1, useCase().nextReaction())
    }

    @Test fun `bypass count and cooldown reset the next day`() = runTest {
        val u = useCase()
        u.continueAnyway("a"); clock.now = clock.now.plusSeconds(61); u.continueAnyway("a")
        assertTrue(u.gifMode("a"))
        clock.now = at("2026-11-27T00:05:00Z")
        assertFalse(u.gifMode("a"))
        assertEquals("stage 1 again", ContinueOutcome.Dismiss, u.continueAnyway("a"))
    }
}
