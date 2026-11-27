package com.dailyflow.data.repository

import com.dailyflow.data.local.dao.AppLimitDao
import com.dailyflow.data.mapper.toDomain
import com.dailyflow.data.mapper.toEntity
import com.dailyflow.domain.model.AppLimit
import com.dailyflow.domain.repository.AppLimitRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class AppLimitRepositoryImpl @Inject constructor(private val dao: AppLimitDao) : AppLimitRepository {
    override fun observeAppLimits(): Flow<List<AppLimit>> = dao.observeAll().map { l -> l.map { it.toDomain() } }
    override suspend fun getAppLimit(id: Long): AppLimit? = dao.getById(id)?.toDomain()
    override suspend fun getLimitFor(packageName: String): AppLimit? = dao.getByPackage(packageName)?.toDomain()
    override suspend fun saveAppLimit(limit: AppLimit): Long = dao.upsert(limit.toEntity())
    override suspend fun deleteAppLimit(id: Long) = dao.delete(id)
}
