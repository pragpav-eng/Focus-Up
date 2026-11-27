package com.dailyflow.domain.model

/** Persisted per app and day: how many times the user bypassed, and until when the overlay is on cooldown. */
data class BypassState(val count: Int = 0, val cooldownUntilMs: Long = 0L)
