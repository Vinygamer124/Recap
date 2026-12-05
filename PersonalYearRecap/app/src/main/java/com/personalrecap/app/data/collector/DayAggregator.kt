package com.personalrecap.app.data.collector

import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.entity.AppUsageEntity
import com.personalrecap.app.core.database.entity.DailyStatsEntity
import com.personalrecap.app.core.database.entity.HourlyUsageEntity
import com.personalrecap.app.core.database.entity.UsageSessionEntity
import java.time.ZoneId

data class ScreenCounts(val screenOn: Int, val unlockEstimate: Int)

data class DayAggregate(
    val daily: DailyStatsEntity,
    val appUsage: List<AppUsageEntity>,
    val hourly: List<HourlyUsageEntity>,
)

object DayAggregator {
    /**
     * Rebuilds one local day from the sessions overlapping it. Sessions crossing midnight are
     * clipped, so each day only receives its own share. [screenCounts] / [notificationCount]
     * must be null when those sources did not cover the day (null = unavailable, not zero).
     */
    fun aggregate(
        epochDay: Long,
        zone: ZoneId,
        sessions: List<UsageSessionEntity>,
        screenCounts: ScreenCounts?,
        notificationCount: Int?,
        isPartial: Boolean,
        nowMs: Long,
        categoryOf: (String) -> Int?,
    ): DayAggregate {
        val dayStart = TimeUtils.startOfDayMs(epochDay, zone)
        val dayEnd = TimeUtils.endOfDayMs(epochDay, zone)

        val perApp = HashMap<String, LongArray>() // [foregroundMs, sessionsStartedToday]
        val perHour = LongArray(24)
        var firstActivity: Long? = null
        var lastActivity: Long? = null
        var sessionCount = 0

        for (s in sessions) {
            val start = maxOf(s.startMs, dayStart)
            val end = minOf(s.endMs, dayEnd)
            if (end <= start) continue
            val acc = perApp.getOrPut(s.packageName) { LongArray(2) }
            acc[0] += end - start
            if (s.startMs >= dayStart) { acc[1]++; sessionCount++ }
            TimeUtils.splitByHour(start, end, zone).forEach { perHour[it.hour] += it.durationMs }
            firstActivity = minOf(firstActivity ?: start, start)
            lastActivity = maxOf(lastActivity ?: end, end)
        }

        val appUsage = perApp.map { (pkg, acc) ->
            AppUsageEntity(
                epochDay = epochDay,
                packageName = pkg,
                foregroundMs = acc[0],
                sessionCount = acc[1].toInt(),
                // A foreground entry is what the platform reports as a launch of the app.
                launchCount = acc[1].toInt(),
                category = categoryOf(pkg),
                updatedAtMs = nowMs,
            )
        }
        val hourly = perHour.withIndex().filter { it.value > 0 }
            .map { HourlyUsageEntity(epochDay, it.index, it.value) }

        val daily = DailyStatsEntity(
            epochDay = epochDay,
            screenTimeMs = appUsage.sumOf { it.foregroundMs },
            activeAppCount = appUsage.size,
            sessionCount = sessionCount,
            interactiveCount = screenCounts?.screenOn,
            unlockEstimate = screenCounts?.unlockEstimate,
            notificationCount = notificationCount,
            firstActivityMs = firstActivity,
            lastActivityMs = lastActivity,
            isPartial = isPartial,
            updatedAtMs = nowMs,
        )
        return DayAggregate(daily, appUsage, hourly)
    }
}
