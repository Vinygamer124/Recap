package com.personalrecap.app.domain.usecase

import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.dao.*
import com.personalrecap.app.core.database.entity.MilestoneEntity
import com.personalrecap.app.data.repository.CollectionMetadataRepository
import com.personalrecap.app.domain.model.DateRange
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Read-only façade over the DAOs for the use cases. */
@Singleton
class StatsRepository @Inject constructor(
    private val appUsage: AppUsageDao,
    private val hourly: HourlyUsageDao,
    private val daily: DailyStatsDao,
    private val notifications: NotificationStatsDao,
    private val battery: BatteryStatsDao,
    private val milestones: MilestoneDao,
    metadata: CollectionMetadataRepository,
    private val clock: Clock,
) {
    val status = metadata.status
    fun today(): Long = TimeUtils.epochDayOf(clock.millis(), clock.zone)

    fun observeDaily(r: DateRange) = daily.observeRange(r.fromDay, r.toDay)
    fun observeAppTotals(r: DateRange) = appUsage.observeTotals(r.fromDay, r.toDay)
    fun observeHourly(r: DateRange) = hourly.observeRange(r.fromDay, r.toDay)
    fun observeNotifications(r: DateRange) = notifications.observeRange(r.fromDay, r.toDay)
    fun observeBattery(r: DateRange) = battery.observeRange(r.fromDay, r.toDay)
    fun observeMilestones(): Flow<List<MilestoneEntity>> = milestones.observeAll()
}
