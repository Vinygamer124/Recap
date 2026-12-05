package com.personalrecap.app.data.repository

import android.content.Context
import android.os.Build
import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.dao.CollectionMetadataDao
import com.personalrecap.app.core.database.entity.CollectionMetadataEntity
import com.personalrecap.app.core.datastore.UserPreferencesRepository
import com.personalrecap.app.core.model.CollectionSource
import com.personalrecap.app.core.model.DataAvailability
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CollectionMetadataRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: CollectionMetadataDao,
    private val prefs: UserPreferencesRepository,
    private val clock: Clock,
) {
    private val mutex = Mutex()

    /** One entry per source; sources never touched yet are reported as UNKNOWN / not started. */
    val status: Flow<Map<CollectionSource, CollectionMetadataEntity>> =
        dao.observeAll().map { rows ->
            CollectionSource.entries.associateWith { source ->
                rows.firstOrNull { it.source == source } ?: notStarted(source)
            }
        }

    /** Records the install date from the package manager (once). */
    suspend fun ensureInstallRecorded() {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        prefs.recordInstallIfAbsent(info.firstInstallTime)
    }

    suspend fun get(source: CollectionSource): CollectionMetadataEntity =
        dao.get(source) ?: notStarted(source)

    private suspend fun update(
        source: CollectionSource,
        transform: (CollectionMetadataEntity) -> CollectionMetadataEntity,
    ) = mutex.withLock { dao.upsert(transform(dao.get(source) ?: notStarted(source))) }

    suspend fun markAvailability(source: CollectionSource, availability: DataAvailability, nowMs: Long) {
        update(source) { m ->
            val available = availability == DataAvailability.AVAILABLE
            m.copy(
                availability = availability,
                enabledAtMs = m.enabledAtMs ?: if (available) nowMs else null,
                // Sources not derived from system event history start "now" when first available.
                firstDataEpochDay = m.firstDataEpochDay
                    ?: if (available && source in SELF_DATED) TimeUtils.epochDayOf(nowMs, clock.zone) else null,
            )
        }
    }

    suspend fun markSynced(
        source: CollectionSource,
        nowMs: Long,
        firstDataEpochDay: Long?,
        cursorMs: Long?,
    ) {
        update(source) { m ->
            m.copy(
                lastSyncAtMs = nowMs,
                firstDataEpochDay = m.firstDataEpochDay ?: firstDataEpochDay,
                cursorMs = cursorMs ?: m.cursorMs,
                historyImported = true,
            )
        }
    }

    private fun notStarted(source: CollectionSource) = CollectionMetadataEntity(
        source = source,
        availability = if (source == CollectionSource.SCREEN_EVENTS && Build.VERSION.SDK_INT < 28)
            DataAvailability.UNSUPPORTED else DataAvailability.UNKNOWN,
        enabledAtMs = null,
        firstDataEpochDay = null,
        lastSyncAtMs = null,
        historyImported = false,
    )

    private companion object {
        val SELF_DATED = setOf(CollectionSource.NOTIFICATIONS, CollectionSource.BATTERY)
    }
}
