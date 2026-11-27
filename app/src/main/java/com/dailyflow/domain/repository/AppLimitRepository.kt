package com.dailyflow.domain.repository

import com.dailyflow.domain.model.AppLimit
import kotlinx.coroutines.flow.Flow

interface AppLimitRepository {
    fun observeAppLimits(): Flow<List<AppLimit>>
    suspend fun getAppLimit(id: Long): AppLimit?
    suspend fun getLimitFor(packageName: String): AppLimit?
    /** Inserts or updates (keyed by package name); returns the limit id. */
    suspend fun saveAppLimit(limit: AppLimit): Long
    suspend fun deleteAppLimit(id: Long)
}
