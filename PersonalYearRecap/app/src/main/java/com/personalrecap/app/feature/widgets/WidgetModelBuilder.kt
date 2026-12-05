package com.personalrecap.app.feature.widgets

import android.content.Context
import com.personalrecap.app.R
import com.personalrecap.app.core.common.DateFormats
import com.personalrecap.app.core.common.formatDuration
import com.personalrecap.app.domain.model.DataState
import com.personalrecap.app.domain.model.Period
import com.personalrecap.app.feature.home.chartLabels
import com.personalrecap.app.feature.home.chartLabelStride
import java.util.Locale
import kotlin.math.abs

object WidgetModelBuilder {

    private fun periodDesc(ctx: Context, p: Period) = ctx.getString(
        when (p) {
            Period.WEEK -> R.string.period_week_desc
            Period.MONTH -> R.string.period_month_desc
            Period.YEAR -> R.string.period_year_desc
        }
    )

    /** [ctx] must already carry the language to render in (see LocaleContext). */
    fun build(kind: WidgetKind, ctx: Context, s: WidgetSnapshot, locale: Locale): WidgetModel {
        val o = s.overview
        val title = when (kind) {
            WidgetKind.SMALL, WidgetKind.MEDIUM -> periodDesc(ctx, s.period)
            WidgetKind.LARGE -> "${ctx.getString(R.string.widget_name_large)} · ${periodDesc(ctx, s.period)}"
            WidgetKind.WEEKLY -> ctx.getString(R.string.recap_week_title)
            WidgetKind.YEARLY -> ctx.getString(R.string.recap_year_title)
            WidgetKind.TREND -> "${ctx.getString(R.string.home_chart_title)} · ${periodDesc(ctx, s.period)}"
        }
        if (o.state != DataState.READY) {
            val msg = ctx.getString(if (o.state == DataState.NO_PERMISSION) R.string.widget_need_access else R.string.widget_collecting)
            return WidgetModel(title, msg, null, null, emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        }

        val avg = o.averageMs?.let { ctx.getString(R.string.home_daily_average, ctx.formatDuration(it)) }
        val change = o.changePercent?.let { c ->
            when {
                c > 0 -> ctx.getString(R.string.home_change_up, abs(c))
                c < 0 -> ctx.getString(R.string.home_change_down, abs(c))
                else -> ctx.getString(R.string.home_change_same)
            }
        }
        val unavailable = ctx.getString(R.string.unavailable)
        val rows = ArrayList<Pair<String, String>>()
        val notes = ArrayList<String>()

        when (kind) {
            WidgetKind.LARGE ->
                rows += ctx.getString(R.string.insight_unlocks) to (o.unlockAvg?.toString() ?: unavailable)
            WidgetKind.WEEKLY, WidgetKind.YEARLY -> {
                change?.let { notes += it }
                if (kind == WidgetKind.YEARLY) {
                    o.busiestMonth?.let { (ym, ms) ->
                        rows += ctx.getString(R.string.widget_busiest_month) to
                            "${DateFormats.monthYear(ym, locale)} · ${ctx.formatDuration(ms)}"
                    }
                    if (o.coveragePartial && o.firstDataDay != null) {
                        notes += ctx.getString(R.string.story_partial, DateFormats.mediumDate(o.firstDataDay, locale))
                    }
                }
                o.highestDay?.let {
                    rows += ctx.getString(R.string.insight_highest_day) to
                        "${DateFormats.shortDay(it.epochDay, locale)} · ${ctx.formatDuration(it.screenTimeMs)}"
                }
            }
            else -> Unit
        }

        val showBars = kind == WidgetKind.LARGE || kind == WidgetKind.TREND
        val labels = if (showBars && o.chart.size <= 12) chartLabels(o.chart, s.period, locale) else emptyList()
        return WidgetModel(
            title = title,
            message = null,
            big = ctx.formatDuration(o.totalMs),
            sub = avg,
            apps = s.topApps.map { WidgetAppLine(it.label, it.icon, ctx.formatDuration(it.totalMs)) },
            bars = if (showBars) o.chart.map { it.value } else emptyList(),
            barLabels = labels,
            rows = rows,
            notes = notes,
        )
    }
}
