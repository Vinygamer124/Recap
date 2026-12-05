package com.personalrecap.app.data.repository

import com.personalrecap.app.core.database.AppDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataManagementRepository @Inject constructor(
    private val db: AppDatabase,
) {
    private val io: CoroutineDispatcher = Dispatchers.IO

    /** Deletes every recorded statistic (all tables). Preferences are kept. */
    suspend fun clearAllData() = withContext(io) { db.clearAllTables() }
}
