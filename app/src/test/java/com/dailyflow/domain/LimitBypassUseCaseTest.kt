package com.dailyflow.domain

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

    @Test fun `the free bypass is available once, then used up`() = runTest {
        val u = useCase()
        assertFalse(u.freeBypassUsed("a"))
        u.register("a")
        assertTrue(u.freeBypassUsed("a"))
        assertFalse("other apps are unaffected", u.freeBypassUsed("b"))
    }

    @Test fun `GIFs loop in order through all nine and start over`() = runTest {
        val u = useCase()
        assertEquals((0..8).toList() + (0..3).toList(), (1..13).map { u.nextReaction() })
    }

    @Test fun `every bypass starts a one-minute cooldown`() = runTest {
        val u = useCase()
        assertFalse(u.isCoolingDown("a"))
        u.register("a")
        assertTrue(u.isCoolingDown("a"))
        clock.advanceMinutes(0); clock.now = clock.now.plusSeconds(59)
        assertTrue(u.isCoolingDown("a"))
        clock.now = clock.now.plusSeconds(2)
        assertFalse(u.isCoolingDown("a"))
        u.register("a")
        assertTrue("a later bypass starts a fresh cooldown", u.isCoolingDown("a"))
        assertFalse("other apps are unaffected", u.isCoolingDown("b"))
    }

    @Test fun `count, cooldown and loop position survive a restart (new use case over the same store)`() = runTest {
        val first = useCase().also { it.register("a") }.nextReaction()
        val restarted = useCase()
        assertTrue("cooldown persisted", restarted.isCoolingDown("a"))
        assertTrue("free bypass stays used", restarted.freeBypassUsed("a"))
        assertEquals("loop continues where it left off", first + 1, restarted.nextReaction())
    }

    @Test fun `bypass count and cooldown reset the next day`() = runTest {
        val u = useCase()
        u.register("a")
        clock.now = at("2026-11-27T00:05:00Z")
        assertFalse(u.isCoolingDown("a"))
        assertFalse("free bypass is available again", u.freeBypassUsed("a"))
    }
}
