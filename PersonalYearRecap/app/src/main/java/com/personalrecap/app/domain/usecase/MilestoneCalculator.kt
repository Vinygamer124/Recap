package com.personalrecap.app.domain.usecase

import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.dao.AppUsageTotal
import com.personalrecap.app.core.database.entity.DailyStatsEntity
import com.personalrecap.app.core.database.entity.MilestoneEntity
import com.personalrecap.app.core.model.MilestoneType
import java.time.LocalDate

/** Derives milestones strictly from recorded rows. No data -> no milestone. Nothing is invented. */
object MilestoneCalculator {
    fun compute(
        daily: List<DailyStatsEntity>,
        topApp: AppUsageTotal?,
        today: Long,
        nowMs: Long,
    ): List<MilestoneEntity> {
        if (daily.isEmpty()) return emptyList()
        val out = ArrayList<MilestoneEntity>()

        out += MilestoneEntity(MilestoneType.FIRST_TRACKED_DAY, daily.minOf { it.epochDay }, null, null, nowMs)

        val complete = daily.filter { !it.isPartial && it.epochDay < today && it.screenTimeMs > 0 }
        complete.maxByOrNull { it.screenTimeMs }?.let {
            out += MilestoneEntity(MilestoneType.LONGEST_USAGE_DAY, it.epochDay, it.screenTimeMs, null, nowMs)
        }
        complete.groupBy { TimeUtils.yearMonthOf(it.epochDay) }
            .mapValues { (_, v) -> v.sumOf { it.screenTimeMs } }
            .maxByOrNull { it.value }?.let { (ym, ms) ->
                out += MilestoneEntity(
                    MilestoneType.MOST_ACTIVE_MONTH,
                    LocalDate.of(ym / 100, ym % 100, 1).toEpochDay(), ms, null, nowMs,
                )
            }
        topApp?.let { out += MilestoneEntity(MilestoneType.MOST_USED_APP, null, it.totalMs, it.packageName, nowMs) }

        // Longest run of consecutive days with recorded usage.
        var bestStart = 0L; var bestLen = 0; var curStart = 0L; var curLen = 0; var prev = Long.MIN_VALUE
        for (d in daily.filter { it.screenTimeMs > 0 }.map { it.epochDay }.sorted()) {
            if (curLen > 0 && d == prev + 1) curLen++ else { curStart = d; curLen = 1 }
            if (curLen > bestLen) { bestLen = curLen; bestStart = curStart }
            prev = d
        }
        if (bestLen > 0) out += MilestoneEntity(MilestoneType.LONGEST_STREAK, bestStart, bestLen.toLong(), null, nowMs)
        return out
    }
}
