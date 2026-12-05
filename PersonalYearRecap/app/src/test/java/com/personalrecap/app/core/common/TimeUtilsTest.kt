package com.personalrecap.app.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TimeUtilsTest {
    private val ny = ZoneId.of("America/New_York")
    private val hcm = ZoneId.of("Asia/Ho_Chi_Minh")
    private val hour = 3_600_000L

    @Test fun springForwardDayIs23Hours() {
        val day = LocalDate.of(2026, 3, 8).toEpochDay()
        assertEquals(23 * hour, TimeUtils.dayLengthMs(day, ny))
    }

    @Test fun fallBackDayIs25Hours() {
        val day = LocalDate.of(2026, 11, 1).toEpochDay()
        assertEquals(25 * hour, TimeUtils.dayLengthMs(day, ny))
    }

    @Test fun regularDayWithoutDstIs24Hours() {
        val day = LocalDate.of(2026, 3, 8).toEpochDay()
        assertEquals(24 * hour, TimeUtils.dayLengthMs(day, hcm))
    }

    @Test fun epochDayUsesLocalZoneNotUtc() {
        // 2026-06-01T23:30 in Ho Chi Minh (UTC+7) is still 2026-06-01 locally, 16:30 UTC.
        val local = LocalDate.of(2026, 6, 1)
        val ms = TimeUtils.startOfDayMs(local.toEpochDay(), hcm) + 23 * hour + 30 * 60_000L
        assertEquals(local.toEpochDay(), TimeUtils.epochDayOf(ms, hcm))
    }

    @Test fun sessionAcrossMidnightIsSplitIntoTwoDays() {
        val day = LocalDate.of(2026, 6, 1).toEpochDay()
        val midnight = TimeUtils.endOfDayMs(day, hcm)
        val slices = TimeUtils.splitByDay(midnight - 10 * 60_000L, midnight + 5 * 60_000L, hcm)
        assertEquals(2, slices.size)
        assertEquals(day, slices[0].epochDay)
        assertEquals(10 * 60_000L, slices[0].durationMs)
        assertEquals(day + 1, slices[1].epochDay)
        assertEquals(5 * 60_000L, slices[1].durationMs)
    }

    @Test fun sessionOnSpringForwardDayKeepsTotalDuration() {
        val day = LocalDate.of(2026, 3, 8).toEpochDay()
        val start = TimeUtils.startOfDayMs(day, ny)
        val end = TimeUtils.endOfDayMs(day + 1, ny)
        val slices = TimeUtils.splitByDay(start, end, ny)
        assertEquals(2, slices.size)
        assertEquals(end - start, slices.sumOf { it.durationMs })
        assertEquals(23 * hour, slices[0].durationMs)
    }

    @Test fun emptyOrInvertedRangeYieldsNoSlices() {
        assertTrue(TimeUtils.splitByDay(100, 100, ny).isEmpty())
        assertTrue(TimeUtils.splitByDay(200, 100, ny).isEmpty())
    }

    @Test fun yearMonthEncoding() {
        assertEquals(202612, TimeUtils.yearMonthOf(LocalDate.of(2026, 12, 3).toEpochDay()))
        assertEquals(2026, TimeUtils.yearOf(LocalDate.of(2026, 12, 3).toEpochDay()))
    }
}
