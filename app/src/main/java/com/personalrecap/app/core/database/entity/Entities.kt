package com.personalrecap.app.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personalrecap.app.core.model.CollectionSource
import com.personalrecap.app.core.model.DataAvailability
import com.personalrecap.app.core.model.MilestoneType

/**
 * Convention: every `epochDay` is a LOCAL calendar day (LocalDate.toEpochDay) in the zone that
 * was active when the row was written. Nullable counters mean "not available", never "0".
 */

/** Per-app, per-day totals. App names/icons are resolved at runtime via PackageManager. */
@Entity(
    tableName = "app_usage",
    primaryKeys = ["epochDay", "packageName"],
    indices = [Index("packageName"), Index("epochDay")],
)
data class AppUsageEntity(
    val epochDay: Long,
    val packageName: String,
    val foregroundMs: Long,
    val sessionCount: Int,
    /** Launch events: null when the platform did not report them. */
    val launchCount: Int?,
    /** ApplicationInfo.category at collection time, null if unknown. */
    val category: Int?,
    val updatedAtMs: Long,
)

/**
 * Foreground sessions kept only for a short window (see [RetentionPolicy]) to allow exact
 * re-aggregation. The unique index makes re-importing the same event idempotent.
 */
@Entity(
    tableName = "usage_sessions",
    indices = [Index(value = ["packageName", "startMs"], unique = true), Index("startMs")],
)
data class UsageSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val startMs: Long,
    val endMs: Long,
)

/** Long-lived hour-of-day buckets that power heatmaps without retaining raw sessions. */
@Entity(tableName = "hourly_usage", primaryKeys = ["epochDay", "hour"])
data class HourlyUsageEntity(
    val epochDay: Long,
    val hour: Int,
    val foregroundMs: Long,
)

@Entity(tableName = "daily_stats")
data class DailyStatsEntity(
    @PrimaryKey val epochDay: Long,
    val screenTimeMs: Long,
    val activeAppCount: Int,
    val sessionCount: Int,
    /** Interactive/unlock-like sessions: null unless a reliable source recorded them. */
    /** Screen-on (interactive) events: null unless the platform recorded them for that day. */
    val interactiveCount: Int?,
    /** ESTIMATE of unlocks = keyguard-hidden events (API 28+). Null when not reliably recorded. */
    val unlockEstimate: Int?,
    val notificationCount: Int?,
    val firstActivityMs: Long?,
    val lastActivityMs: Long?,
    /** True when collection covered only part of the day (install day, permission gap). */
    val isPartial: Boolean,
    val updatedAtMs: Long,
)

@Entity(tableName = "monthly_stats")
data class MonthlyStatsEntity(
    /** yyyyMM */
    @PrimaryKey val yearMonth: Int,
    val screenTimeMs: Long,
    val activeDays: Int,
    val topPackage: String?,
    val topPackageMs: Long?,
    val isPartial: Boolean,
    val updatedAtMs: Long,
)

@Entity(tableName = "yearly_stats")
data class YearlyStatsEntity(
    @PrimaryKey val year: Int,
    val screenTimeMs: Long,
    val activeDays: Int,
    val topPackage: String?,
    val topPackageMs: Long?,
    val mostActiveYearMonth: Int?,
    val mostActiveEpochDay: Long?,
    val isPartial: Boolean,
    val updatedAtMs: Long,
)

/** Counts only. Notification content/titles are never read or stored. */
@Entity(
    tableName = "notification_stats",
    primaryKeys = ["epochDay", "packageName"],
    indices = [Index("packageName")],
)
data class NotificationStatsEntity(
    val epochDay: Long,
    val packageName: String,
    val count: Int,
)

@Entity(tableName = "battery_stats")
data class BatteryStatsEntity(
    @PrimaryKey val epochDay: Long,
    val chargeEventCount: Int,
    /** Null when plug/unplug pairs were not both observed. */
    val chargingDurationMs: Long?,
    val minLevelPercent: Int?,
    val maxLevelPercent: Int?,
)

/** One row per milestone type, always derived from recorded data. */
@Entity(tableName = "milestones")
data class MilestoneEntity(
    @PrimaryKey val type: MilestoneType,
    val epochDay: Long?,
    val value: Long?,
    val packageName: String?,
    val computedAtMs: Long,
)

/** Per-source coverage: when collection began and whether the source can deliver data. */
@Entity(tableName = "collection_metadata")
data class CollectionMetadataEntity(
    @PrimaryKey val source: CollectionSource,
    val availability: DataAvailability,
    /** When we first started (or were first allowed) to collect from this source. */
    val enabledAtMs: Long?,
    /** First local day for which this source has data. */
    val firstDataEpochDay: Long?,
    val lastSyncAtMs: Long?,
    /** Whether system history (e.g. UsageStats) was already imported once. */
    val historyImported: Boolean,
    /** Incremental checkpoint (ms): the next sync re-reads events starting here. */
    val cursorMs: Long? = null,
)

/**
 * Tiny log of screen/keyguard events (timestamp + type only). The composite key makes
 * re-reading overlapping windows idempotent; pruned with the session retention window.
 */
@Entity(tableName = "screen_events", primaryKeys = ["timeMs", "type"])
data class ScreenEventEntity(
    val timeMs: Long,
    val type: Int,
)
