package com.dailyflow.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dailyflow.domain.model.BypassState
import com.dailyflow.domain.repository.BypassRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** One preference per app ("day:count:cooldownUntilMs", written atomically) plus the index of the last cat GIF. */
class BypassRepositoryImpl @Inject constructor(
    private val store: DataStore<Preferences>,
) : BypassRepository {

    private fun key(pkg: String) = stringPreferencesKey("bypass_$pkg")
    private val lastKey = stringPreferencesKey("bypass_last_reaction")

    override suspend fun state(packageName: String, epochDay: Long): BypassState {
        val parts = store.data.first()[key(packageName)]?.split(':') ?: return BypassState()
        val day = parts.getOrNull(0)?.toLongOrNull()
        val count = parts.getOrNull(1)?.toIntOrNull()
        val until = parts.getOrNull(2)?.toLongOrNull()
        return if (day == epochDay && count != null && until != null) BypassState(count, until) else BypassState()
    }

    override suspend fun save(packageName: String, epochDay: Long, state: BypassState) {
        store.edit { it[key(packageName)] = "$epochDay:${state.count}:${state.cooldownUntilMs}" }
    }

    override suspend fun lastReaction(): Int? = store.data.first()[lastKey]?.toIntOrNull()

    override suspend fun saveLastReaction(index: Int) {
        store.edit { it[lastKey] = index.toString() }
    }
}
