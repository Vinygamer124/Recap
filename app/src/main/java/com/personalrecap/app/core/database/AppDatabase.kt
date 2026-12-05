package com.personalrecap.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import com.personalrecap.app.core.database.dao.*
import com.personalrecap.app.core.database.entity.*

@Database(
    entities = [
        AppUsageEntity::class,
        UsageSessionEntity::class,
        HourlyUsageEntity::class,
        ScreenEventEntity::class,
        DailyStatsEntity::class,
        MonthlyStatsEntity::class,
        YearlyStatsEntity::class,
        NotificationStatsEntity::class,
        BatteryStatsEntity::class,
        MilestoneEntity::class,
        CollectionMetadataEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appUsageDao(): AppUsageDao
    abstract fun usageSessionDao(): UsageSessionDao
    abstract fun hourlyUsageDao(): HourlyUsageDao
    abstract fun screenEventDao(): ScreenEventDao
    abstract fun dailyStatsDao(): DailyStatsDao
    abstract fun monthlyStatsDao(): MonthlyStatsDao
    abstract fun yearlyStatsDao(): YearlyStatsDao
    abstract fun notificationStatsDao(): NotificationStatsDao
    abstract fun batteryStatsDao(): BatteryStatsDao
    abstract fun milestoneDao(): MilestoneDao
    abstract fun collectionMetadataDao(): CollectionMetadataDao

    companion object {
        const val NAME = "year_recap.db"

        /**
         * Add explicit migrations here whenever [version] is bumped. We deliberately do NOT use
         * fallbackToDestructiveMigration(): history that Android no longer exposes cannot be
         * rebuilt, so wiping the DB on upgrade would lose data permanently.
         */
        val MIGRATIONS: Array<Migration> = emptyArray()
    }
}
