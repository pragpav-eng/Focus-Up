package com.dailyflow.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.dailyflow.domain.repository.OnboardingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class OnboardingRepositoryImpl @Inject constructor(
    private val store: DataStore<Preferences>,
) : OnboardingRepository {
    private val key = booleanPreferencesKey("onboarding_completed")

    override val completed: Flow<Boolean> = store.data.map { it[key] == true }

    override suspend fun markCompleted() {
        store.edit { it[key] = true }
    }
}
