package com.personalrecap.app.feature.home

import com.personalrecap.app.core.common.DateFormats
import com.personalrecap.app.domain.model.ChartPoint
import com.personalrecap.app.domain.model.Period
import java.util.Locale

/** X-axis labels: weekday initials for a week, day numbers for a month, month names for a year. */
fun chartLabels(points: List<ChartPoint>, period: Period, locale: Locale): List<String> = points.map {
    when (period) {
        Period.WEEK -> DateFormats.weekdayShortOfDay(it.key, locale)
        Period.MONTH -> DateFormats.dayOfMonth(it.key)
        Period.YEAR -> DateFormats.monthShort(it.key.toInt(), locale)
    }
}

fun chartLabelStride(count: Int): Int = if (count > 12) 5 else 1
