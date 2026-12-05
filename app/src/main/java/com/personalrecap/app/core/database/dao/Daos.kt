package com.personalrecap.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.personalrecap.app.core.database.entity.*
import kotlinx.coroutines.flow.Flow

/** Aggregated per-package totals over a range. */
data class AppUsageTotal(val packageName: String, val totalMs: Long, val sessions: Int)

/** Per-package totals incl. how many distinct days the app was used and its (optional) category. */
data class AppUsageSummary(
    val packageName: String,
    val totalMs: Long,
    val sessions: Int,
    val activeDays: Int,
    val category: Int?,
)

@Dao
interface AppUsageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<AppUsageEntity>)

    @Query(
        """SELECT packageName, SUM(foregroundMs) AS totalMs, SUM(sessionCount) AS sessions
           FROM app_usage WHERE epochDay BETWEEN :fromDay AND :toDay
           GROUP BY packageName ORDER BY totalMs DESC LIMIT :limit"""
    )
    fun observeTop(fromDay: Long, toDay: Long, limit: Int): Flow<List<AppUsageTotal>>

    @Query(
        """SELECT packageName, SUM(foregroundMs) AS totalMs, SUM(sessionCount) AS sessions,
                  COUNT(DISTINCT epochDay) AS activeDays, MAX(category) AS category
           FROM app_usage WHERE epochDay BETWEEN :fromDay AND :toDay
           GROUP BY packageName ORDER BY totalMs DESC"""
    )
    fun observeTotals(fromDay: Long, toDay: Long): Flow<List<AppUsageSummary>>

    @Query("SELECT * FROM app_usage WHERE epochDay BETWEEN :fromDay AND :toDay")
    suspend fun getRange(fromDay: Long, toDay: Long): List<AppUsageEntity>

    @Query(
        """SELECT packageName, SUM(foregroundMs) AS totalMs, SUM(sessionCount) AS sessions
           FROM app_usage WHERE epochDay BETWEEN :fromDay AND :toDay
           GROUP BY packageName ORDER BY totalMs DESC LIMIT 1"""
    )
    suspend fun topPackage(fromDay: Long, toDay: Long): AppUsageTotal?

    @Query("DELETE FROM app_usage WHERE epochDay >= :fromDay")
    suspend fun deleteFrom(fromDay: Long)
}

@Dao
interface UsageSessionDao {
    /** IGNORE + unique(packageName,startMs) = duplicate-event protection. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<UsageSessionEntity>): List<Long>

    @Query("SELECT * FROM usage_sessions WHERE startMs >= :fromMs AND startMs < :toMs ORDER BY startMs")
    suspend fun getRange(fromMs: Long, toMs: Long): List<UsageSessionEntity>

    @Query("DELETE FROM usage_sessions WHERE startMs < :beforeMs")
    suspend fun deleteBefore(beforeMs: Long): Int

    @Query("SELECT MAX(endMs) FROM usage_sessions")
    suspend fun lastEndMs(): Long?

    /** Sessions overlapping [fromMs, toMs) — including ones that started before it. */
    @Query("SELECT * FROM usage_sessions WHERE startMs < :toMs AND endMs > :fromMs ORDER BY startMs")
    suspend fun getOverlapping(fromMs: Long, toMs: Long): List<UsageSessionEntity>
}

@Dao
interface HourlyUsageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<HourlyUsageEntity>)

    @Query("SELECT * FROM hourly_usage WHERE epochDay BETWEEN :fromDay AND :toDay")
    fun observeRange(fromDay: Long, toDay: Long): Flow<List<HourlyUsageEntity>>

    @Query("DELETE FROM hourly_usage WHERE epochDay >= :fromDay")
    suspend fun deleteFrom(fromDay: Long)
}

@Dao
interface DailyStatsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<DailyStatsEntity>)

    @Query("SELECT * FROM daily_stats WHERE epochDay BETWEEN :fromDay AND :toDay ORDER BY epochDay")
    fun observeRange(fromDay: Long, toDay: Long): Flow<List<DailyStatsEntity>>

    @Query("SELECT * FROM daily_stats WHERE epochDay BETWEEN :fromDay AND :toDay ORDER BY epochDay")
    suspend fun getRange(fromDay: Long, toDay: Long): List<DailyStatsEntity>

    @Query("SELECT MIN(epochDay) FROM daily_stats")
    suspend fun firstDay(): Long?
}

@Dao
interface MonthlyStatsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MonthlyStatsEntity>)

    @Query("SELECT * FROM monthly_stats ORDER BY yearMonth")
    fun observeAll(): Flow<List<MonthlyStatsEntity>>
}

@Dao
interface YearlyStatsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<YearlyStatsEntity>)

    @Query("SELECT * FROM yearly_stats ORDER BY year")
    fun observeAll(): Flow<List<YearlyStatsEntity>>
}

@Dao
interface NotificationStatsDao {
    /** Atomic increment-or-insert so concurrent listener callbacks never lose counts. */
    @Query("UPDATE notification_stats SET count = count + :delta WHERE epochDay = :epochDay AND packageName = :packageName")
    suspend fun increment(epochDay: Long, packageName: String, delta: Int): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(item: NotificationStatsEntity): Long

    @Query("SELECT SUM(count) FROM notification_stats WHERE epochDay = :epochDay")
    suspend fun totalForDay(epochDay: Long): Int?

    @Query("SELECT * FROM notification_stats WHERE epochDay BETWEEN :fromDay AND :toDay")
    fun observeRange(fromDay: Long, toDay: Long): Flow<List<NotificationStatsEntity>>
}

@Dao
interface BatteryStatsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: BatteryStatsEntity)

    @Query("SELECT * FROM battery_stats WHERE epochDay = :epochDay")
    suspend fun get(epochDay: Long): BatteryStatsEntity?

    @Query("SELECT * FROM battery_stats WHERE epochDay BETWEEN :fromDay AND :toDay ORDER BY epochDay")
    fun observeRange(fromDay: Long, toDay: Long): Flow<List<BatteryStatsEntity>>
}

@Dao
interface MilestoneDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MilestoneEntity>)

    @Query("SELECT * FROM milestones")
    fun observeAll(): Flow<List<MilestoneEntity>>
}

@Dao
interface CollectionMetadataDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CollectionMetadataEntity)

    @Query("SELECT * FROM collection_metadata")
    fun observeAll(): Flow<List<CollectionMetadataEntity>>

    @Query("SELECT * FROM collection_metadata WHERE source = :source")
    suspend fun get(source: com.personalrecap.app.core.model.CollectionSource): CollectionMetadataEntity?
}

@Dao
interface ScreenEventDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<ScreenEventEntity>)

    @Query("SELECT COUNT(*) FROM screen_events WHERE timeMs >= :fromMs AND timeMs < :toMs AND type = :type")
    suspend fun count(fromMs: Long, toMs: Long, type: Int): Int

    @Query("DELETE FROM screen_events WHERE timeMs < :beforeMs")
    suspend fun deleteBefore(beforeMs: Long): Int
}
