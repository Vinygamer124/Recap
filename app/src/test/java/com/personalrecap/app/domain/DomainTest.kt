package com.personalrecap.app.domain

import com.personalrecap.app.core.database.dao.AppUsageSummary
import com.personalrecap.app.core.database.entity.DailyStatsEntity
import com.personalrecap.app.core.database.entity.HourlyUsageEntity
import com.personalrecap.app.core.model.DataAvailability
import com.personalrecap.app.core.model.MilestoneType
import com.personalrecap.app.domain.model.*
import com.personalrecap.app.domain.usecase.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

private const val H = 3_600_000L

private fun day(d: Long, ms: Long, partial: Boolean = false, unlock: Int? = null) = DailyStatsEntity(
    epochDay = d, screenTimeMs = ms, activeAppCount = 1, sessionCount = 1, interactiveCount = null,
    unlockEstimate = unlock, notificationCount = null, firstActivityMs = null, lastActivityMs = null,
    isPartial = partial, updatedAtMs = 0,
)

private fun app(pkg: String, ms: Long, sessions: Int = 1, days: Int = 1, cat: Int? = null) =
    AppUsageSummary(pkg, ms, sessions, days, cat)

class PeriodResolverTest {
    private val today = LocalDate.of(2026, 12, 5).toEpochDay()

    @Test fun weekIsLastSevenDaysAndPreviousIsTheSevenBefore() {
        val c = PeriodResolver.current(Period.WEEK, today)
        assertEquals(7, c.length)
        val p = PeriodResolver.previous(Period.WEEK, c)
        assertEquals(c.fromDay - 7, p.fromDay)
        assertEquals(c.fromDay - 1, p.toDay)
    }

    @Test fun monthSoFarIsComparedWithSameNumberOfDaysOfPreviousMonth() {
        val c = PeriodResolver.current(Period.MONTH, today)
        assertEquals(LocalDate.of(2026, 12, 1).toEpochDay(), c.fromDay)
        val p = PeriodResolver.previous(Period.MONTH, c)
        assertEquals(LocalDate.of(2026, 11, 1).toEpochDay(), p.fromDay)
        assertEquals(c.length, p.length)
    }

    @Test fun previousMonthIsClippedWhenShorter() {
        val d = LocalDate.of(2026, 3, 31).toEpochDay()
        val c = PeriodResolver.current(Period.MONTH, d)
        assertEquals(LocalDate.of(2026, 2, 28).toEpochDay(), PeriodResolver.previous(Period.MONTH, c).toDay)
    }

    @Test fun yearComparesWithSameSpanOfPreviousYear() {
        val c = PeriodResolver.current(Period.YEAR, today)
        val p = PeriodResolver.previous(Period.YEAR, c)
        assertEquals(LocalDate.of(2025, 1, 1).toEpochDay(), p.fromDay)
        assertEquals(LocalDate.of(2025, 12, 5).toEpochDay(), p.toDay)
    }
}

class OverviewBuilderTest {
    private val today = LocalDate.of(2026, 12, 5).toEpochDay()
    private val range = PeriodResolver.current(Period.WEEK, today)

    private fun build(daily: List<DailyStatsEntity>, prev: List<DailyStatsEntity> = emptyList(), usage: DataAvailability = DataAvailability.AVAILABLE) =
        OverviewBuilder.build(Period.WEEK, range, today, daily, prev, emptyList(), usage, daily.minOfOrNull { it.epochDay })

    @Test fun noRowsMeansCollectingOrNoPermissionNeverZeroStats() {
        assertEquals(DataState.COLLECTING, build(emptyList()).state)
        assertEquals(DataState.NO_PERMISSION, build(emptyList(), usage = DataAvailability.PERMISSION_DENIED).state)
        assertNull(build(emptyList()).averageMs)
    }

    @Test fun averageSkipsPartialFirstDayAndToday() {
        val o = build(listOf(day(today - 3, 100 * H, partial = true), day(today - 2, 2 * H), day(today - 1, 3 * H), day(today, 10 * H)))
        assertEquals(DataState.READY, o.state)
        assertEquals(115 * H, o.totalMs) // totals include everything recorded
        assertEquals(5 * H / 2, o.averageMs) // average only uses the 2 complete days
        assertEquals(3 * H, o.highestDay!!.screenTimeMs)
        assertEquals(2 * H, o.lowestDay!!.screenTimeMs)
    }

    @Test fun highestAndLowestNeedAtLeastTwoCompleteDays() {
        val o = build(listOf(day(today - 1, 3 * H), day(today, 1 * H)))
        assertNull(o.highestDay)
        assertNull(o.lowestDay)
    }

    @Test fun changePercentComparesAverages() {
        val o = build(listOf(day(today - 2, 3 * H), day(today - 1, 3 * H)), prev = listOf(day(today - 9, 2 * H), day(today - 8, 2 * H)))
        assertEquals(50, o.changePercent)
    }

    @Test fun unlockAverageIsNullWhenNeverRecorded() {
        assertNull(build(listOf(day(today - 2, H), day(today - 1, H))).unlockAvg)
        assertEquals(30, build(listOf(day(today - 2, H, unlock = 20), day(today - 1, H, unlock = 40))).unlockAvg)
    }

    @Test fun chartKeepsMissingDaysAsNull() {
        val o = build(listOf(day(today - 1, H)))
        assertEquals(7, o.chart.size)
        assertNull(o.chart.first().value)
        assertEquals(H, o.chart[5].value)
    }

    @Test fun coveragePartialWhenDataStartsInsideThePeriod() {
        assertTrue(build(listOf(day(today - 1, H))).coveragePartial)
    }
}

class RankingBuilderTest {
    @Test fun ranksChangesAndNewApps() {
        val current = listOf(app("a", 5 * H), app("b", 3 * H), app("c", H))
        val previous = listOf(app("b", 9 * H), app("a", 4 * H))
        val r = RankingBuilder.build(current, previous, RankSort.DURATION)
        assertEquals(listOf("a", "b", "c"), r.items.map { it.summary.packageName })
        assertEquals(2, r.items[0].previousRank) // a: 2 -> 1
        assertEquals(1, r.items[1].previousRank) // b: 1 -> 2
        assertTrue(r.items[2].isNew)
        assertEquals(100f, r.items.sumOf { it.sharePercent.toDouble() }.toFloat(), 0.01f)
    }

    @Test fun sortBySessionsAndDaysUsed() {
        val list = listOf(app("a", 5 * H, sessions = 2, days = 5), app("b", H, sessions = 9, days = 1))
        assertEquals("b", RankingBuilder.build(list, emptyList(), RankSort.SESSIONS).items.first().summary.packageName)
        assertEquals("a", RankingBuilder.build(list, emptyList(), RankSort.DAYS_USED).items.first().summary.packageName)
    }

    @Test fun noPreviousDataMeansNoNewBadges() {
        val r = RankingBuilder.build(listOf(app("a", H)), emptyList(), RankSort.DURATION)
        assertFalse(r.hasPrevious)
        assertFalse(r.items.single().isNew)
    }

    @Test fun categoriesOnlyWhenAvailable() {
        assertFalse(RankingBuilder.build(listOf(app("a", H)), emptyList(), RankSort.DURATION).hasCategories)
        assertTrue(RankingBuilder.build(listOf(app("a", H, cat = 4)), emptyList(), RankSort.DURATION).hasCategories)
    }
}

class HabitsBuilderTest {
    private val monday = LocalDate.of(2026, 6, 1).toEpochDay() // a Monday

    @Test fun matrixDayPartsAndTopHours() {
        val range = DateRange(monday, monday + 6)
        val h = HabitsBuilder.build(
            Period.WEEK, range, monday + 10,
            hourly = listOf(HourlyUsageEntity(monday, 9, H), HourlyUsageEntity(monday, 23, 2 * H)),
            daily = listOf(day(monday, 3 * H)),
            screenEvents = DataAvailability.AVAILABLE,
        )
        assertEquals(H, h.matrix[0][9])
        assertEquals(H, h.dayParts[DayPart.MORNING])
        assertEquals(2 * H, h.dayParts[DayPart.NIGHT])
        assertEquals(23, h.topHours.first().first)
        assertEquals(1, h.weekdayDayCounts[0])
    }

    @Test fun unlockStatsStayNullWithoutData() {
        val h = HabitsBuilder.build(Period.WEEK, DateRange(monday, monday + 6), monday + 10, emptyList(), listOf(day(monday, H)), DataAvailability.UNSUPPORTED)
        assertNull(h.unlockAvg)
        assertFalse(h.hasData)
    }
}

class MilestoneAndChartTest {
    private val today = LocalDate.of(2026, 12, 5).toEpochDay()

    @Test fun milestonesComeOnlyFromRecordedData() {
        assertTrue(MilestoneCalculator.compute(emptyList(), null, today, 0).isEmpty())
        val rows = listOf(day(today - 4, H, partial = true), day(today - 3, 2 * H), day(today - 2, 5 * H), day(today - 1, H), day(today, 20 * H))
        val m = MilestoneCalculator.compute(rows, null, today, 0).associateBy { it.type }
        assertEquals(today - 4, m.getValue(MilestoneType.FIRST_TRACKED_DAY).epochDay)
        assertEquals(today - 2, m.getValue(MilestoneType.LONGEST_USAGE_DAY).epochDay) // today is excluded
        assertEquals(5L, m.getValue(MilestoneType.LONGEST_STREAK).value)
        assertFalse(m.containsKey(MilestoneType.MOST_USED_APP)) // no app data -> no milestone
    }

    @Test fun streakBreaksOnMissingDay() {
        val rows = listOf(day(1, H), day(2, H), day(4, H), day(5, H), day(6, H))
        val streak = MilestoneCalculator.compute(rows, null, 100, 0).first { it.type == MilestoneType.LONGEST_STREAK }
        assertEquals(3L, streak.value)
        assertEquals(4L, streak.epochDay)
    }

    @Test fun yearChartGroupsByMonthAndKeepsUnknownAsNull() {
        val range = DateRange(LocalDate.of(2026, 1, 1).toEpochDay(), LocalDate.of(2026, 3, 31).toEpochDay())
        val jan1 = LocalDate.of(2026, 1, 1).toEpochDay()
        val pts = ChartBuilder.points(Period.YEAR, range) { d -> if (d == jan1) 5L else if (d < jan1 + 59) null else 0L }
        assertEquals(3, pts.size)
        assertEquals(5L, pts[0].value)
        assertNull(pts[1].value) // February: nothing known
        assertEquals(0L, pts[2].value) // March: known zero
    }
}
