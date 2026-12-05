package com.personalrecap.app.domain.usecase

import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.dao.AppUsageSummary
import com.personalrecap.app.core.database.entity.BatteryStatsEntity
import com.personalrecap.app.core.database.entity.CollectionMetadataEntity
import com.personalrecap.app.core.database.entity.DailyStatsEntity
import com.personalrecap.app.core.database.entity.HourlyUsageEntity
import com.personalrecap.app.core.database.entity.NotificationStatsEntity
import com.personalrecap.app.core.model.DataAvailability
import com.personalrecap.app.domain.model.*
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

object ChartBuilder {
    /** Per day for WEEK/MONTH, per calendar month for YEAR. Null value = no data for the slot. */
    fun points(
        period: Period,
        range: DateRange,
        aggregate: (List<Long>) -> Long = { it.sum() },
        valueOfDay: (Long) -> Long?,
    ): List<ChartPoint> {
        if (period != Period.YEAR) return (range.fromDay..range.toDay).map { ChartPoint(it, valueOfDay(it)) }
        val byMonth = LinkedHashMap<Int, MutableList<Long>>()
        for (d in range.fromDay..range.toDay) {
            val list = byMonth.getOrPut(TimeUtils.yearMonthOf(d)) { ArrayList() }
            valueOfDay(d)?.let { list += it }
        }
        return byMonth.map { (ym, v) -> ChartPoint(ym.toLong(), if (v.isEmpty()) null else aggregate(v)) }
    }
}

object OverviewBuilder {
    private fun isWeekend(day: Long) =
        LocalDate.ofEpochDay(day).dayOfWeek.let { it == DayOfWeek.SATURDAY || it == DayOfWeek.SUNDAY }

    fun build(
        period: Period,
        range: DateRange,
        today: Long,
        daily: List<DailyStatsEntity>,
        previous: List<DailyStatsEntity>,
        apps: List<AppUsageSummary>,
        usage: DataAvailability,
        firstDataDay: Long?,
    ): Overview {
        val state = when {
            daily.isNotEmpty() -> DataState.READY
            usage == DataAvailability.PERMISSION_DENIED || usage == DataAvailability.UNSUPPORTED -> DataState.NO_PERMISSION
            else -> DataState.COLLECTING
        }
        // Today (still running) and the partial first day would drag averages down.
        val complete = daily.filter { !it.isPartial && it.epochDay < today }
        val basis = complete.ifEmpty { daily }
        val average = if (basis.isEmpty()) null else basis.sumOf { it.screenTimeMs } / basis.size

        val prevBasis = previous.filter { !it.isPartial }.ifEmpty { previous }
        val prevAverage = if (prevBasis.isEmpty()) null else prevBasis.sumOf { it.screenTimeMs } / prevBasis.size
        val change = if (average != null && prevAverage != null && prevAverage > 0)
            ((average - prevAverage) * 100.0 / prevAverage).roundToInt() else null

        val byDay = daily.associateBy { it.epochDay }
        val chart = ChartBuilder.points(period, range) { byDay[it]?.screenTimeMs }

        val weekday = complete.filter { !isWeekend(it.epochDay) }
        val weekend = complete.filter { isWeekend(it.epochDay) }
        val unlocks = complete.mapNotNull { it.unlockEstimate }

        return Overview(
            period = period,
            range = range,
            state = state,
            collectionPaused = usage == DataAvailability.PERMISSION_DENIED && daily.isNotEmpty(),
            chart = chart,
            totalMs = daily.sumOf { it.screenTimeMs },
            averageMs = average,
            changePercent = change,
            topApp = apps.firstOrNull(),
            highestDay = if (complete.size >= 2) complete.maxByOrNull { it.screenTimeMs } else null,
            lowestDay = if (complete.size >= 2) complete.minByOrNull { it.screenTimeMs } else null,
            weekdayAvgMs = if (weekday.isEmpty()) null else weekday.sumOf { it.screenTimeMs } / weekday.size,
            weekendAvgMs = if (weekend.isEmpty()) null else weekend.sumOf { it.screenTimeMs } / weekend.size,
            unlockAvg = if (unlocks.isEmpty()) null else unlocks.sum() / unlocks.size,
            busiestMonth = daily.groupBy { TimeUtils.yearMonthOf(it.epochDay) }
                .mapValues { (_, v) -> v.sumOf { it.screenTimeMs } }
                .filterValues { it > 0 }.maxByOrNull { it.value }?.toPair(),
            firstDataDay = firstDataDay,
            coveragePartial = firstDataDay != null && firstDataDay > range.fromDay,
        )
    }
}

object RankingBuilder {
    private fun key(s: AppUsageSummary, sort: RankSort): Long = when (sort) {
        RankSort.DURATION -> s.totalMs
        RankSort.SESSIONS -> s.sessions.toLong()
        RankSort.DAYS_USED -> s.activeDays.toLong()
    }

    private fun sorted(list: List<AppUsageSummary>, sort: RankSort) =
        list.sortedWith(compareByDescending<AppUsageSummary> { key(it, sort) }
            .thenByDescending { it.totalMs }.thenBy { it.packageName })

    fun build(current: List<AppUsageSummary>, previous: List<AppUsageSummary>, sort: RankSort): AppRanking {
        val total = current.sumOf { it.totalMs }
        val prevRank = sorted(previous, sort).withIndex().associate { it.value.packageName to it.index + 1 }
        val hasPrevious = previous.isNotEmpty()
        val items = sorted(current, sort).mapIndexed { i, s ->
            val pr = prevRank[s.packageName]
            RankedApp(
                summary = s,
                rank = i + 1,
                previousRank = pr,
                isNew = hasPrevious && pr == null,
                sharePercent = if (total > 0) s.totalMs * 100f / total else 0f,
            )
        }
        val categories = current.groupBy { it.category }
            .map { (c, v) -> CategoryShare(c, v.sumOf { it.totalMs }) }
            .sortedByDescending { it.totalMs }
        return AppRanking(items, total, hasPrevious, categories, current.any { it.category != null })
    }
}

object HabitsBuilder {
    fun build(
        period: Period,
        range: DateRange,
        today: Long,
        hourly: List<HourlyUsageEntity>,
        daily: List<DailyStatsEntity>,
        screenEvents: DataAvailability,
    ): Habits {
        val matrix = Array(7) { LongArray(24) }
        val parts = DayPart.entries.associateWith { 0L }.toMutableMap()
        val perHour = LongArray(24)
        for (h in hourly) {
            val wd = LocalDate.ofEpochDay(h.epochDay).dayOfWeek.value - 1
            matrix[wd][h.hour] += h.foregroundMs
            perHour[h.hour] += h.foregroundMs
            parts[DayPart.of(h.hour)] = parts.getValue(DayPart.of(h.hour)) + h.foregroundMs
        }
        val counts = IntArray(7)
        daily.forEach { counts[LocalDate.ofEpochDay(it.epochDay).dayOfWeek.value - 1]++ }

        val complete = daily.filter { !it.isPartial && it.epochDay < today }
        val unlocks = complete.mapNotNull { it.unlockEstimate }
        val screenOn = complete.mapNotNull { it.interactiveCount }
        val byDay = daily.associateBy { it.epochDay }
        val chart = ChartBuilder.points(period, range, aggregate = { it.sum() / it.size }) {
            byDay[it]?.unlockEstimate?.toLong()
        }
        return Habits(
            period = period,
            range = range,
            hasData = hourly.isNotEmpty(),
            matrix = matrix.map { it.toList() },
            weekdayDayCounts = counts.toList(),
            dayParts = parts,
            topHours = perHour.withIndex().filter { it.value > 0 }
                .sortedByDescending { it.value }.take(3).map { it.index to it.value },
            screenEvents = screenEvents,
            unlockAvg = if (unlocks.isEmpty()) null else unlocks.sum() / unlocks.size,
            screenOnAvg = if (screenOn.isEmpty()) null else screenOn.sum() / screenOn.size,
            unlockChart = chart,
        )
    }
}

object NotificationRecapBuilder {
    fun build(
        period: Period,
        range: DateRange,
        today: Long,
        rows: List<NotificationStatsEntity>,
        meta: CollectionMetadataEntity,
    ): NotificationRecap {
        val first = meta.firstDataEpochDay
        val coveredFrom = if (first == null) null else maxOf(range.fromDay, first)
        val coveredDays = if (coveredFrom == null || coveredFrom > minOf(range.toDay, today)) 0
        else (minOf(range.toDay, today) - coveredFrom + 1).toInt()
        val total = rows.sumOf { it.count }
        val perDay = rows.groupBy { it.epochDay }.mapValues { (_, v) -> v.sumOf { it.count }.toLong() }
        return NotificationRecap(
            availability = meta.availability,
            firstDataDay = first,
            hasData = rows.isNotEmpty(),
            total = total,
            avgPerDay = if (coveredDays > 0) total / coveredDays else null,
            topApps = rows.groupBy { it.packageName }.map { (p, v) -> p to v.sumOf { it.count } }
                .sortedByDescending { it.second }.take(5),
            chart = ChartBuilder.points(period, range) { d ->
                if (first == null || d < first) null else perDay[d] ?: 0L
            },
        )
    }
}

object BatteryRecapBuilder {
    fun build(
        period: Period,
        range: DateRange,
        today: Long,
        rows: List<BatteryStatsEntity>,
        meta: CollectionMetadataEntity,
    ): BatteryRecap {
        val first = meta.firstDataEpochDay
        val coveredFrom = if (first == null) null else maxOf(range.fromDay, first)
        val end = minOf(range.toDay, today)
        val coveredDays = if (coveredFrom == null || coveredFrom > end) 0 else (end - coveredFrom + 1).toInt()
        val events = rows.sumOf { it.chargeEventCount }
        val durations = rows.mapNotNull { it.chargingDurationMs }
        val byDay = rows.associateBy { it.epochDay }
        return BatteryRecap(
            firstDataDay = first,
            chargeEvents = events,
            perDay = if (coveredDays > 0) events.toFloat() / coveredDays else null,
            avgChargeMs = if (durations.isEmpty() || events == 0) null else durations.sum() / events,
            lowestLevel = rows.mapNotNull { it.minLevelPercent }.minOrNull(),
            highestLevel = rows.mapNotNull { it.maxLevelPercent }.maxOrNull(),
            chart = ChartBuilder.points(period, range) { d ->
                if (first == null || d < first) null else byDay[d]?.chargeEventCount?.toLong() ?: 0L
            },
        )
    }
}
