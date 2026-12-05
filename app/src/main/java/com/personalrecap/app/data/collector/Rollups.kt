package com.personalrecap.app.data.collector

import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.dao.AppUsageTotal
import com.personalrecap.app.core.database.entity.DailyStatsEntity
import com.personalrecap.app.core.database.entity.MonthlyStatsEntity
import com.personalrecap.app.core.database.entity.YearlyStatsEntity
import java.time.LocalDate

object Rollups {
    fun monthRange(yearMonth: Int): LongRange {
        val first = LocalDate.of(yearMonth / 100, yearMonth % 100, 1)
        return first.toEpochDay()..(first.toEpochDay() + first.lengthOfMonth() - 1)
    }

    fun yearRange(year: Int): LongRange =
        LocalDate.of(year, 1, 1).toEpochDay()..LocalDate.of(year, 12, 31).toEpochDay()

    /** Null when the month has no recorded days (nothing to summarise). */
    fun month(
        yearMonth: Int,
        days: List<DailyStatsEntity>,
        top: AppUsageTotal?,
        firstDataDay: Long?,
        nowMs: Long,
    ): MonthlyStatsEntity? {
        if (days.isEmpty()) return null
        return MonthlyStatsEntity(
            yearMonth = yearMonth,
            screenTimeMs = days.sumOf { it.screenTimeMs },
            activeDays = days.count { it.screenTimeMs > 0 },
            topPackage = top?.packageName,
            topPackageMs = top?.totalMs,
            isPartial = firstDataDay != null && firstDataDay > monthRange(yearMonth).first,
            updatedAtMs = nowMs,
        )
    }

    fun year(
        year: Int,
        days: List<DailyStatsEntity>,
        top: AppUsageTotal?,
        firstDataDay: Long?,
        nowMs: Long,
    ): YearlyStatsEntity? {
        if (days.isEmpty()) return null
        val busiestMonth = days.groupBy { TimeUtils.yearMonthOf(it.epochDay) }
            .mapValues { (_, v) -> v.sumOf { it.screenTimeMs } }
            .filterValues { it > 0 }.maxByOrNull { it.value }?.key
        val busiestDay = days.filter { it.screenTimeMs > 0 }.maxByOrNull { it.screenTimeMs }?.epochDay
        return YearlyStatsEntity(
            year = year,
            screenTimeMs = days.sumOf { it.screenTimeMs },
            activeDays = days.count { it.screenTimeMs > 0 },
            topPackage = top?.packageName,
            topPackageMs = top?.totalMs,
            mostActiveYearMonth = busiestMonth,
            mostActiveEpochDay = busiestDay,
            isPartial = firstDataDay != null && firstDataDay > yearRange(year).first,
            updatedAtMs = nowMs,
        )
    }
}
