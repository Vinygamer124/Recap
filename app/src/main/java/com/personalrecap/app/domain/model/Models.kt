package com.personalrecap.app.domain.model

import com.personalrecap.app.core.database.dao.AppUsageSummary
import com.personalrecap.app.core.database.entity.DailyStatsEntity
import com.personalrecap.app.core.database.entity.MilestoneEntity
import com.personalrecap.app.core.model.DataAvailability
import java.time.LocalDate

enum class Period { WEEK, MONTH, YEAR }

data class DateRange(val fromDay: Long, val toDay: Long) {
    val length: Int get() = (toDay - fromDay + 1).toInt()
}

object PeriodResolver {
    /** WEEK = last 7 days, MONTH = this calendar month so far, YEAR = this calendar year so far. */
    fun current(period: Period, today: Long): DateRange {
        val t = LocalDate.ofEpochDay(today)
        return when (period) {
            Period.WEEK -> DateRange(today - 6, today)
            Period.MONTH -> DateRange(t.withDayOfMonth(1).toEpochDay(), today)
            Period.YEAR -> DateRange(t.withDayOfYear(1).toEpochDay(), today)
        }
    }

    /** Previous period of the SAME length, so MONTH/YEAR "so far" are compared fairly. */
    fun previous(period: Period, current: DateRange): DateRange = when (period) {
        Period.WEEK -> DateRange(current.fromDay - 7, current.fromDay - 1)
        Period.MONTH -> {
            val start = LocalDate.ofEpochDay(current.fromDay).minusMonths(1)
            val end = start.plusMonths(1).minusDays(1).toEpochDay()
            DateRange(start.toEpochDay(), minOf(start.toEpochDay() + current.length - 1, end))
        }
        Period.YEAR -> {
            val start = LocalDate.ofEpochDay(current.fromDay).minusYears(1)
            val end = start.plusYears(1).minusDays(1).toEpochDay()
            DateRange(start.toEpochDay(), minOf(start.toEpochDay() + current.length - 1, end))
        }
    }
}

enum class DataState { NO_PERMISSION, COLLECTING, READY }

/** value == null means "no data for this slot" (rendered differently from 0). */
data class ChartPoint(val key: Long, val value: Long?)

data class Overview(
    val period: Period,
    val range: DateRange,
    val state: DataState,
    /** Permission revoked although older data exists. */
    val collectionPaused: Boolean,
    /** Per day (week/month) or per month (year). */
    val chart: List<ChartPoint>,
    val totalMs: Long,
    val averageMs: Long?,
    val changePercent: Int?,
    val topApp: AppUsageSummary?,
    val highestDay: DailyStatsEntity?,
    val lowestDay: DailyStatsEntity?,
    val weekdayAvgMs: Long?,
    val weekendAvgMs: Long?,
    /** ESTIMATE; null when no reliable data. */
    val unlockAvg: Int?,
    /** yyyyMM to total ms. */
    val busiestMonth: Pair<Int, Long>?,
    val firstDataDay: Long?,
    val coveragePartial: Boolean,
)

enum class RankSort { DURATION, SESSIONS, DAYS_USED }

data class RankedApp(
    val summary: AppUsageSummary,
    val rank: Int,
    /** Null when the app was not in the previous period or there is no previous data. */
    val previousRank: Int?,
    val isNew: Boolean,
    val sharePercent: Float,
)

data class CategoryShare(val category: Int?, val totalMs: Long)

data class AppRanking(
    val items: List<RankedApp>,
    val totalMs: Long,
    val hasPrevious: Boolean,
    val categories: List<CategoryShare>,
    val hasCategories: Boolean,
)

enum class DayPart {
    MORNING, AFTERNOON, EVENING, NIGHT;

    companion object {
        fun of(hour: Int): DayPart = when (hour) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..21 -> EVENING
            else -> NIGHT
        }
    }
}

data class Habits(
    val period: Period,
    val range: DateRange,
    val hasData: Boolean,
    /** [weekday 0=Mon..6=Sun][hour 0..23] -> foreground ms. */
    val matrix: List<List<Long>>,
    /** How many days of each weekday have data (for per-day averages). */
    val weekdayDayCounts: List<Int>,
    val dayParts: Map<DayPart, Long>,
    val topHours: List<Pair<Int, Long>>,
    val screenEvents: DataAvailability,
    val unlockAvg: Int?,
    val screenOnAvg: Int?,
    val unlockChart: List<ChartPoint>,
)

data class NotificationRecap(
    val availability: DataAvailability,
    val firstDataDay: Long?,
    val hasData: Boolean,
    val total: Int,
    val avgPerDay: Int?,
    val topApps: List<Pair<String, Int>>,
    val chart: List<ChartPoint>,
)

data class BatteryRecap(
    val firstDataDay: Long?,
    val chargeEvents: Int,
    val perDay: Float?,
    val avgChargeMs: Long?,
    val lowestLevel: Int?,
    val highestLevel: Int?,
    val chart: List<ChartPoint>,
)

data class RecapData(
    val period: Period,
    val overview: Overview,
    val topApps: List<RankedApp>,
    val habits: Habits,
    val notifications: NotificationRecap,
    val battery: BatteryRecap,
    val milestones: List<MilestoneEntity>,
)
