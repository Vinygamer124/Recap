package com.personalrecap.app.data.collector

import android.os.Build
import androidx.room.withTransaction
import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.AppDatabase
import com.personalrecap.app.core.database.RetentionPolicy
import com.personalrecap.app.core.model.CollectionSource
import com.personalrecap.app.core.model.DataAvailability
import com.personalrecap.app.data.repository.CollectionMetadataRepository
import com.personalrecap.app.service.battery.BatterySnapshotReader
import com.personalrecap.app.service.battery.ChargingTracker
import com.personalrecap.app.service.usage.PermissionChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One incremental pass: battery snapshot -> notification availability -> usage events ->
 * aggregation -> roll-ups -> retention. Idempotent: re-reading events never double counts.
 */
@Singleton
class SyncCoordinator @Inject constructor(
    private val permissions: PermissionChecker,
    private val reader: UsageEventsReader,
    private val batteryReader: BatterySnapshotReader,
    private val chargingTracker: ChargingTracker,
    private val categories: PackageCategoryResolver,
    private val metadata: CollectionMetadataRepository,
    private val milestones: com.personalrecap.app.domain.usecase.MilestoneUpdater,
    private val db: AppDatabase,
    private val clock: Clock,
) {
    private val mutex = Mutex() // no two syncs inside this process at once

    suspend fun sync() {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val now = clock.millis()
                val zone = clock.zone
                syncBattery(now)
                syncNotificationAvailability(now)
                syncUsage(now, zone)
                applyRetention(now)
            }
        }
    }

    private suspend fun syncBattery(now: Long) {
        val s = batteryReader.read()
        chargingTracker.record(now, s.levelPercent, s.isCharging)
        metadata.markAvailability(CollectionSource.BATTERY, DataAvailability.AVAILABLE, now)
        metadata.markSynced(CollectionSource.BATTERY, now, null, null)
    }

    private suspend fun syncNotificationAvailability(now: Long) {
        if (permissions.isNotificationAccessEnabled()) {
            metadata.markAvailability(CollectionSource.NOTIFICATIONS, DataAvailability.AVAILABLE, now)
        } else if (metadata.get(CollectionSource.NOTIFICATIONS).enabledAtMs != null) {
            // Was enabled once, now revoked: say so instead of showing zeros.
            metadata.markAvailability(CollectionSource.NOTIFICATIONS, DataAvailability.PERMISSION_DENIED, now)
        }
    }

    private suspend fun markUsageDenied(now: Long, screenSupported: Boolean) {
        metadata.markAvailability(CollectionSource.USAGE_STATS, DataAvailability.PERMISSION_DENIED, now)
        if (screenSupported) {
            metadata.markAvailability(CollectionSource.SCREEN_EVENTS, DataAvailability.PERMISSION_DENIED, now)
        }
    }

    private suspend fun syncUsage(now: Long, zone: ZoneId) {
        val screenSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        if (!permissions.isUsageAccessGranted()) return markUsageDenied(now, screenSupported)

        metadata.markAvailability(CollectionSource.USAGE_STATS, DataAvailability.AVAILABLE, now)
        metadata.markAvailability(
            CollectionSource.SCREEN_EVENTS,
            if (screenSupported) DataAvailability.AVAILABLE else DataAvailability.UNSUPPORTED,
            now,
        )

        val usageMeta = metadata.get(CollectionSource.USAGE_STATS)
        val cursor = usageMeta.cursorMs
        val earliest = now - INITIAL_BACKFILL_MS
        val fromMs = if (cursor == null) earliest else maxOf(cursor - OVERLAP_MS, earliest)
        // After a long gap (e.g. permission revoked) Android may have dropped the events in
        // between; days we cannot vouch for are left unwritten (= unknown) rather than zero.
        val longGap = cursor != null && now - cursor > SAFE_GAP_MS

        val raw = try {
            reader.read(fromMs, now)
        } catch (_: SecurityException) {
            return markUsageDenied(now, screenSupported)
        }
        val parsed = UsageEventParser.parse(raw)

        db.withTransaction {
            db.usageSessionDao().insertAll(parsed.sessions)
            db.screenEventDao().insertAll(parsed.screenEvents)
        }

        val firstEventDay = parsed.firstEventMs?.let { TimeUtils.epochDayOf(it, zone) }
        val firstDay = usageMeta.firstDataEpochDay ?: firstEventDay
        val screenFirstDay = if (screenSupported) {
            metadata.get(CollectionSource.SCREEN_EVENTS).firstDataEpochDay ?: firstEventDay
        } else null

        if (firstDay != null) {
            var fromDay = TimeUtils.epochDayOf(fromMs, zone)
            if (longGap && firstEventDay != null) fromDay = firstEventDay
            fromDay = maxOf(fromDay, firstDay)
            rebuild(fromDay, TimeUtils.epochDayOf(now, zone), firstDay, screenFirstDay, now, zone)
            milestones.update(now)
        }

        val newCursor = parsed.openSessionStartMs?.let { minOf(it, now) } ?: now
        metadata.markSynced(CollectionSource.USAGE_STATS, now, firstDay, newCursor)
        if (screenSupported) metadata.markSynced(CollectionSource.SCREEN_EVENTS, now, screenFirstDay, newCursor)
    }

    private suspend fun rebuild(
        fromDay: Long,
        toDay: Long,
        firstDay: Long,
        screenFirstDay: Long?,
        now: Long,
        zone: ZoneId,
    ) {
        val notif = metadata.get(CollectionSource.NOTIFICATIONS)
        val notifFirstDay = if (notif.availability == DataAvailability.AVAILABLE) notif.firstDataEpochDay else null

        val aggregates = ArrayList<DayAggregate>()
        for (day in fromDay..toDay) {
            val start = TimeUtils.startOfDayMs(day, zone)
            val end = TimeUtils.endOfDayMs(day, zone)
            val counts = if (screenFirstDay != null && day >= screenFirstDay) {
                ScreenCounts(
                    screenOn = db.screenEventDao().count(start, end, UsageEventTypes.SCREEN_INTERACTIVE),
                    unlockEstimate = db.screenEventDao().count(start, end, UsageEventTypes.KEYGUARD_HIDDEN),
                )
            } else null
            val notifCount = if (notifFirstDay != null && day >= notifFirstDay) {
                db.notificationStatsDao().totalForDay(day) ?: 0
            } else null
            aggregates += DayAggregator.aggregate(
                epochDay = day,
                zone = zone,
                sessions = db.usageSessionDao().getOverlapping(start, end),
                screenCounts = counts,
                notificationCount = notifCount,
                isPartial = day == firstDay,
                nowMs = now,
                categoryOf = categories::categoryOf,
            )
        }

        db.withTransaction {
            db.appUsageDao().deleteFrom(fromDay)
            db.hourlyUsageDao().deleteFrom(fromDay)
            db.appUsageDao().upsertAll(aggregates.flatMap { it.appUsage })
            db.hourlyUsageDao().upsertAll(aggregates.flatMap { it.hourly })
            db.dailyStatsDao().upsertAll(aggregates.map { it.daily })

            val months = (fromDay..toDay).map { TimeUtils.yearMonthOf(it) }.distinct()
            db.monthlyStatsDao().upsertAll(months.mapNotNull { ym ->
                val r = Rollups.monthRange(ym)
                Rollups.month(
                    ym,
                    db.dailyStatsDao().getRange(r.first, r.last),
                    db.appUsageDao().topPackage(r.first, r.last),
                    firstDay, now,
                )
            })
            val years = (fromDay..toDay).map { TimeUtils.yearOf(it) }.distinct()
            db.yearlyStatsDao().upsertAll(years.mapNotNull { y ->
                val r = Rollups.yearRange(y)
                Rollups.year(
                    y,
                    db.dailyStatsDao().getRange(r.first, r.last),
                    db.appUsageDao().topPackage(r.first, r.last),
                    firstDay, now,
                )
            })
        }
    }

    private suspend fun applyRetention(now: Long) {
        val cutoff = now - RetentionPolicy.SESSION_RETENTION_DAYS * DAY_MS
        db.usageSessionDao().deleteBefore(cutoff)
        db.screenEventDao().deleteBefore(cutoff)
    }

    private companion object {
        const val DAY_MS = 86_400_000L
        const val INITIAL_BACKFILL_MS = 14 * DAY_MS // Android keeps far less; we take what exists
        const val OVERLAP_MS = 5 * 60_000L
        const val SAFE_GAP_MS = 5 * DAY_MS
    }
}
