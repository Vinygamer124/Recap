package com.personalrecap.app.service.notification

import androidx.room.withTransaction
import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.AppDatabase
import com.personalrecap.app.core.database.entity.NotificationStatsEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Counts notifications per app per day. Only package name + time are used; never content. */
@Singleton
class NotificationRecorder @Inject constructor(
    private val db: AppDatabase,
    private val clock: Clock,
) {
    private val mutex = Mutex()

    // Updates of one notification re-fire onNotificationPosted with the same key + postTime.
    private val seen = object : LinkedHashMap<String, Boolean>(256, 0.75f, false) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?) = size > 500
    }

    /** Returns true if it was counted, false if it was a duplicate. */
    suspend fun record(key: String, packageName: String, postTimeMs: Long): Boolean = mutex.withLock {
        if (seen.put("$key|$postTimeMs", true) != null) return@withLock false
        val day = TimeUtils.epochDayOf(postTimeMs, clock.zone)
        val dao = db.notificationStatsDao()
        db.withTransaction {
            if (dao.increment(day, packageName, 1) == 0) {
                dao.insertIfAbsent(NotificationStatsEntity(day, packageName, 1))
            }
        }
        true
    }
}
