package com.personalrecap.app.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** A slice of a time range that falls inside a single local calendar day. */
data class DaySlice(val epochDay: Long, val startMs: Long, val endMs: Long) {
    val durationMs: Long get() = endMs - startMs
}

/** A slice of a time range inside one local clock hour. */
data class HourSlice(val epochDay: Long, val hour: Int, val durationMs: Long)

/**
 * All date maths goes through [ZoneId] + [LocalDate] so DST days (23h / 25h) and
 * timezone changes are handled by java.time instead of "86_400_000 ms" arithmetic.
 */
object TimeUtils {

    fun epochDayOf(millis: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

    fun startOfDayMs(epochDay: Long, zone: ZoneId): Long =
        LocalDate.ofEpochDay(epochDay).atStartOfDay(zone).toInstant().toEpochMilli()

    /** Exclusive end of the local day (= start of the next one). */
    fun endOfDayMs(epochDay: Long, zone: ZoneId): Long = startOfDayMs(epochDay + 1, zone)

    fun dayLengthMs(epochDay: Long, zone: ZoneId): Long =
        endOfDayMs(epochDay, zone) - startOfDayMs(epochDay, zone)

    /** Local hour 0..23. During a DST fall-back the repeated hour shares one bucket. */
    fun hourOfDay(millis: Long, zone: ZoneId): Int =
        Instant.ofEpochMilli(millis).atZone(zone).hour

    /** yyyyMM, e.g. 202612. */
    fun yearMonthOf(epochDay: Long): Int {
        val d = LocalDate.ofEpochDay(epochDay)
        return d.year * 100 + d.monthValue
    }

    fun yearOf(epochDay: Long): Int = LocalDate.ofEpochDay(epochDay).year

    /** Splits [startMs, endMs) at local midnights. */
    fun splitByDay(startMs: Long, endMs: Long, zone: ZoneId): List<DaySlice> {
        if (endMs <= startMs) return emptyList()
        val out = ArrayList<DaySlice>(2)
        var cursor = startMs
        while (cursor < endMs) {
            val day = epochDayOf(cursor, zone)
            val next = minOf(endMs, endOfDayMs(day, zone))
            if (next <= cursor) break // defensive: never loop forever
            out += DaySlice(day, cursor, next)
            cursor = next
        }
        return out
    }

    /** Splits [startMs, endMs) at local clock-hour boundaries (works for 30/45-minute zones). */
    fun splitByHour(startMs: Long, endMs: Long, zone: ZoneId): List<HourSlice> {
        if (endMs <= startMs) return emptyList()
        val out = ArrayList<HourSlice>()
        var cursor = startMs
        while (cursor < endMs) {
            val z = Instant.ofEpochMilli(cursor).atZone(zone)
            val next = minOf(endMs, z.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant().toEpochMilli())
            if (next <= cursor) break
            out += HourSlice(z.toLocalDate().toEpochDay(), z.hour, next - cursor)
            cursor = next
        }
        return out
    }
}
