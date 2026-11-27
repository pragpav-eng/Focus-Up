package com.dailyflow.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import com.dailyflow.domain.repository.LimitNoticeRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** One tiny preference per app: the epoch day on which its warning was last shown. */
class LimitNoticeRepositoryImpl @Inject constructor(
    private val store: DataStore<Preferences>,
) : LimitNoticeRepository {

    private fun key(pkg: String) = longPreferencesKey("limit_warned_$pkg")

    override suspend fun wasWarned(packageName: String, epochDay: Long): Boolean =
        store.data.first()[key(packageName)] == epochDay

    override suspend fun markWarned(packageName: String, epochDay: Long) {
        store.edit { it[key(packageName)] = epochDay }
    }
}
