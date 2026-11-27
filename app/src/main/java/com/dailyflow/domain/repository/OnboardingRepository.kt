package com.dailyflow.domain.repository

import kotlinx.coroutines.flow.Flow

/** Remembers whether the first-launch permissions onboarding has been finished (or skipped). */
interface OnboardingRepository {
    /** Emits the stored flag; false on a fresh install. */
    val completed: Flow<Boolean>
    suspend fun markCompleted()
}
