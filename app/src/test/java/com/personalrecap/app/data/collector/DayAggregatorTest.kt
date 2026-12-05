package com.personalrecap.app.data.collector

import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.entity.UsageSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DayAggregatorTest {
    private val zone = ZoneId.of("UTC")
    private val hour = 3_600_000L
    private val day = LocalDate.of(2026, 6, 1).toEpochDay()
    private val start = TimeUtils.startOfDayMs(day, zone)

    private fun agg(day: Long, sessions: List<UsageSessionEntity>, counts: ScreenCounts? = null, notif: Int? = null) =
        DayAggregator.aggregate(day, zone, sessions, counts, notif, false, 0L) { null }

    @Test fun sessionAcrossMidnightIsSplitBetweenDays() {
        val s = UsageSessionEntity(packageName = "a", startMs = start + 23 * hour, endMs = start + 25 * hour)
        val d1 = agg(day, listOf(s))
        val d2 = agg(day + 1, listOf(s))
        assertEquals(hour, d1.daily.screenTimeMs)
        assertEquals(hour, d2.daily.screenTimeMs)
        assertEquals(1, d1.daily.sessionCount)
        assertEquals(0, d2.daily.sessionCount) // counted on the day it started
        assertEquals(23, d1.hourly.single().hour)
        assertEquals(0, d2.hourly.single().hour)
    }

    @Test fun sessionSpanningHoursFillsEachBucket() {
        val s = UsageSessionEntity(packageName = "a", startMs = start + 9 * hour + 30 * 60_000L, endMs = start + 11 * hour + 15 * 60_000L)
        val h = agg(day, listOf(s)).hourly.associate { it.hour to it.foregroundMs }
        assertEquals(30 * 60_000L, h[9])
        assertEquals(hour, h[10])
        assertEquals(15 * 60_000L, h[11])
    }

    @Test fun unavailableCountersStayNullNotZero() {
        val d = agg(day, emptyList()).daily
        assertNull(d.interactiveCount)
        assertNull(d.unlockEstimate)
        assertNull(d.notificationCount)
        assertEquals(0L, d.screenTimeMs)
    }

    @Test fun providedCountersAreKept() {
        val d = agg(day, emptyList(), ScreenCounts(12, 7), 30).daily
        assertEquals(12, d.interactiveCount)
        assertEquals(7, d.unlockEstimate)
        assertEquals(30, d.notificationCount)
    }

    @Test fun perAppTotalsAndActiveAppCount() {
        val a = UsageSessionEntity(packageName = "a", startMs = start, endMs = start + hour)
        val a2 = UsageSessionEntity(packageName = "a", startMs = start + 2 * hour, endMs = start + 3 * hour)
        val b = UsageSessionEntity(packageName = "b", startMs = start + 4 * hour, endMs = start + 4 * hour + 60_000L)
        val r = agg(day, listOf(a, a2, b))
        assertEquals(2, r.daily.activeAppCount)
        assertEquals(3, r.daily.sessionCount)
        assertEquals(2 * hour, r.appUsage.first { it.packageName == "a" }.foregroundMs)
        assertEquals(start, r.daily.firstActivityMs)
        assertTrue(r.daily.lastActivityMs!! > start + 4 * hour)
    }
}
