package com.personalrecap.app.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .build()

    /** Injectable clock so time-dependent logic is testable. Zone is read at call time. */
    @Provides @Singleton
    fun provideClock(): Clock = Clock.systemDefaultZone()

    @Provides fun appUsageDao(db: AppDatabase) = db.appUsageDao()
    @Provides fun usageSessionDao(db: AppDatabase) = db.usageSessionDao()
    @Provides fun hourlyUsageDao(db: AppDatabase) = db.hourlyUsageDao()
    @Provides fun screenEventDao(db: AppDatabase) = db.screenEventDao()
    @Provides fun dailyStatsDao(db: AppDatabase) = db.dailyStatsDao()
    @Provides fun monthlyStatsDao(db: AppDatabase) = db.monthlyStatsDao()
    @Provides fun yearlyStatsDao(db: AppDatabase) = db.yearlyStatsDao()
    @Provides fun notificationStatsDao(db: AppDatabase) = db.notificationStatsDao()
    @Provides fun batteryStatsDao(db: AppDatabase) = db.batteryStatsDao()
    @Provides fun milestoneDao(db: AppDatabase) = db.milestoneDao()
    @Provides fun collectionMetadataDao(db: AppDatabase) = db.collectionMetadataDao()
}
