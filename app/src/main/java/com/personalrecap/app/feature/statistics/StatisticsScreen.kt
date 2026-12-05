package com.personalrecap.app.feature.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalrecap.app.R
import com.personalrecap.app.core.common.DateFormats
import com.personalrecap.app.core.common.durationText
import com.personalrecap.app.core.common.formatDuration
import com.personalrecap.app.core.designsystem.AppIcon
import com.personalrecap.app.core.designsystem.BarChart
import com.personalrecap.app.core.designsystem.CoverageBanner
import com.personalrecap.app.core.designsystem.EmptyState
import com.personalrecap.app.core.designsystem.HeatmapGrid
import com.personalrecap.app.core.designsystem.NoteText
import com.personalrecap.app.core.designsystem.PeriodChips
import com.personalrecap.app.core.designsystem.SectionTitle
import com.personalrecap.app.core.designsystem.ShareBar
import com.personalrecap.app.core.designsystem.StatCard
import com.personalrecap.app.core.designsystem.rememberAppInfo
import com.personalrecap.app.core.model.DataAvailability
import com.personalrecap.app.domain.model.*
import com.personalrecap.app.feature.home.chartLabelStride
import com.personalrecap.app.feature.home.chartLabels
import com.personalrecap.app.feature.settings.launchFirstAvailable
import java.util.Locale

@Composable
fun StatisticsScreen(viewModel: StatisticsViewModel = hiltViewModel()) {
    val period by viewModel.period.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(R.string.stats_tab_apps, R.string.stats_tab_habits, R.string.stats_tab_notifications, R.string.stats_tab_battery)
    val locale = LocalConfiguration.current.locales[0]

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text(
            stringResource(R.string.stats_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
        )
        PeriodChips(period, viewModel::setPeriod, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
            tabs.forEachIndexed { i, res ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(res)) })
            }
        }
        when (tab) {
            0 -> AppsTab(viewModel, locale)
            1 -> HabitsTab(viewModel, locale)
            2 -> NotificationsTab(viewModel, locale)
            else -> BatteryTab(viewModel, locale)
        }
    }
}

private val TabPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp)

@Composable
private fun categoryLabel(category: Int?): String = stringResource(
    when (category) {
        0 -> R.string.category_game
        1 -> R.string.category_audio
        2 -> R.string.category_video
        3 -> R.string.category_image
        4 -> R.string.category_social
        5 -> R.string.category_news
        6 -> R.string.category_maps
        7 -> R.string.category_productivity
        else -> R.string.category_other
    }
)

// ---------------------------------------------------------------- Apps

@Composable
private fun AppsTab(vm: StatisticsViewModel, locale: Locale) {
    val ranking by vm.ranking.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val r = ranking

    LazyColumn(Modifier.fillMaxSize(), contentPadding = TabPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(sort == RankSort.DURATION, { vm.setSort(RankSort.DURATION) }, { Text(stringResource(R.string.sort_duration)) })
                FilterChip(sort == RankSort.SESSIONS, { vm.setSort(RankSort.SESSIONS) }, { Text(stringResource(R.string.sort_sessions)) })
                FilterChip(sort == RankSort.DAYS_USED, { vm.setSort(RankSort.DAYS_USED) }, { Text(stringResource(R.string.sort_days)) })
            }
        }
        when {
            r == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            r.items.isEmpty() -> item {
                EmptyState(stringResource(R.string.state_collecting_title), stringResource(R.string.state_collecting_body))
            }
            else -> {
                if (r.hasCategories) item {
                    StatCard {
                        SectionTitle(stringResource(R.string.apps_categories))
                        r.categories.take(6).forEach {
                            ShareBar(categoryLabel(it.category), durationText(it.totalMs), if (r.totalMs > 0) it.totalMs.toFloat() / r.totalMs else 0f)
                        }
                    }
                }
                if (r.hasPrevious) item { NoteText(stringResource(R.string.apps_compare_note)) }
                items(r.items, key = { it.summary.packageName }) { AppRow(it, sort, r.hasPrevious) }
            }
        }
    }
}

@Composable
private fun AppRow(app: RankedApp, sort: RankSort, hasPrevious: Boolean) {
    val s = app.summary
    val label = rememberAppInfo(s.packageName)?.label ?: s.packageName
    StatCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("${app.rank}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(28.dp))
            AppIcon(s.packageName, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(
                    when (sort) {
                        RankSort.DURATION -> durationText(s.totalMs)
                        RankSort.SESSIONS -> stringResource(R.string.apps_sessions_count, s.sessions)
                        RankSort.DAYS_USED -> stringResource(R.string.apps_days_count, s.activeDays)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (hasPrevious) {
                val delta = app.previousRank?.let { it - app.rank }
                Text(
                    when {
                        app.isNew -> stringResource(R.string.rank_new)
                        delta == null || delta == 0 -> stringResource(R.string.rank_same)
                        delta > 0 -> stringResource(R.string.rank_up, delta)
                        else -> stringResource(R.string.rank_down, -delta)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        app.isNew || (delta ?: 0) > 0 -> MaterialTheme.colorScheme.primary
                        (delta ?: 0) < 0 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
        LinearProgressIndicator(
            progress = { (app.sharePercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

// ---------------------------------------------------------------- Habits

@Composable
private fun HabitsTab(vm: StatisticsViewModel, locale: Locale) {
    val habits by vm.habits.collectAsStateWithLifecycle()
    val overview by vm.overview.collectAsStateWithLifecycle()
    val h = habits
    val context = LocalContext.current

    LazyColumn(Modifier.fillMaxSize(), contentPadding = TabPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (h == null) { item { LinearProgressIndicator(Modifier.fillMaxWidth()) }; return@LazyColumn }
        if (!h.hasData) {
            item { EmptyState(stringResource(R.string.state_collecting_title), stringResource(R.string.state_collecting_body)) }
            return@LazyColumn
        }

        item {
            var selected by remember(h.period) { mutableStateOf<Pair<Int, Int>?>(null) }
            StatCard {
                SectionTitle(stringResource(R.string.heatmap_title))
                HeatmapGrid(
                    matrix = h.matrix,
                    rowLabels = (0..6).map { DateFormats.weekdayShort(it, locale) },
                    selected = selected,
                    onSelect = { r, c -> selected = r to c },
                )
                val sel = selected
                if (sel == null) {
                    NoteText(stringResource(R.string.heatmap_hint))
                } else {
                    val (r, c) = sel
                    val total = h.matrix[r][c]
                    val dayName = DateFormats.weekdayLong(r, locale)
                    val hours = stringResource(R.string.hour_range, c, (c + 1) % 24)
                    if (total <= 0L) {
                        Text(stringResource(R.string.heatmap_detail_none, dayName, hours), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(stringResource(R.string.heatmap_detail_total, dayName, hours, durationText(total)), style = MaterialTheme.typography.bodyMedium)
                        val days = h.weekdayDayCounts[r]
                        if (days > 0) {
                            NoteText(stringResource(R.string.heatmap_detail_avg, durationText(total / days), dayName, days))
                        }
                    }
                }
            }
        }

        item {
            val total = h.dayParts.values.sum().coerceAtLeast(1L)
            StatCard {
                SectionTitle(stringResource(R.string.habits_dayparts))
                DayPart.entries.forEach { part ->
                    val ms = h.dayParts[part] ?: 0L
                    ShareBar(
                        stringResource(
                            when (part) {
                                DayPart.MORNING -> R.string.daypart_morning
                                DayPart.AFTERNOON -> R.string.daypart_afternoon
                                DayPart.EVENING -> R.string.daypart_evening
                                DayPart.NIGHT -> R.string.daypart_night
                            }
                        ),
                        durationText(ms),
                        ms.toFloat() / total,
                    )
                }
            }
        }

        if (h.topHours.isNotEmpty()) item {
            StatCard {
                SectionTitle(stringResource(R.string.habits_peak_hours))
                h.topHours.forEach { (hour, ms) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.hour_range, hour, (hour + 1) % 24), style = MaterialTheme.typography.bodyMedium)
                        Text(durationText(ms), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        item {
            val o = overview
            StatCard {
                SectionTitle(stringResource(R.string.habits_weekday_weekend))
                if (o?.weekdayAvgMs == null && o?.weekendAvgMs == null) {
                    NoteText(stringResource(R.string.unavailable))
                } else {
                    o?.weekdayAvgMs?.let { LabeledValue(stringResource(R.string.insight_weekdays), durationText(it)) }
                    o?.weekendAvgMs?.let { LabeledValue(stringResource(R.string.insight_weekend), durationText(it)) }
                }
            }
        }

        item {
            StatCard {
                SectionTitle(stringResource(R.string.unlocks_title))
                if (h.unlockAvg != null) {
                    Text(stringResource(R.string.unlocks_avg, h.unlockAvg), style = MaterialTheme.typography.titleLarge)
                    h.screenOnAvg?.let { Text(stringResource(R.string.screen_on_avg, it), style = MaterialTheme.typography.bodyMedium) }
                    NoteText(stringResource(if (h.period == Period.YEAR) R.string.unlocks_chart_monthly else R.string.unlocks_chart_daily))
                    BarChart(
                        values = h.unlockChart.map { it.value },
                        labels = chartLabels(h.unlockChart, h.period, locale),
                        formatValue = { it.toString() },
                        labelStride = chartLabelStride(h.unlockChart.size),
                    )
                    NoteText(stringResource(R.string.unlocks_note))
                } else {
                    NoteText(
                        stringResource(
                            when (h.screenEvents) {
                                DataAvailability.UNSUPPORTED -> R.string.unlocks_unavailable_old
                                DataAvailability.AVAILABLE -> R.string.unlocks_unavailable_none
                                else -> R.string.unlocks_unavailable_perm
                            }
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LabeledValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

// ---------------------------------------------------------------- Notifications

@Composable
private fun NotificationsTab(vm: StatisticsViewModel, locale: Locale) {
    val recap by vm.notifications.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val n = recap
    val context = LocalContext.current

    LazyColumn(Modifier.fillMaxSize(), contentPadding = TabPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            n == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            n.availability != DataAvailability.AVAILABLE && !n.hasData -> item {
                EmptyState(
                    title = stringResource(R.string.notif_unavailable_title),
                    body = stringResource(R.string.notif_unavailable_body),
                    actionLabel = stringResource(R.string.permission_open_settings),
                    onAction = { launchFirstAvailable(context, vm.notificationAccessIntents()) },
                )
            }
            else -> {
                n.firstDataDay?.let { d -> item { CoverageBanner(stringResource(R.string.notif_since, DateFormats.mediumDate(d, locale))) } }
                if (n.availability != DataAvailability.AVAILABLE) {
                    item { CoverageBanner(stringResource(R.string.notif_unavailable_title)) }
                }
                if (!n.hasData) {
                    item { NoteText(stringResource(R.string.notif_none)) }
                } else {
                    item {
                        StatCard {
                            Text(stringResource(R.string.notif_total, n.total), style = MaterialTheme.typography.headlineSmall)
                            n.avgPerDay?.let { Text(stringResource(R.string.notif_avg, it), style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                    item {
                        StatCard {
                            SectionTitle(stringResource(R.string.notif_trend))
                            BarChart(
                                values = n.chart.map { it.value },
                                labels = chartLabels(n.chart, period, locale),
                                formatValue = { it.toString() },
                                labelStride = chartLabelStride(n.chart.size),
                            )
                        }
                    }
                    item {
                        StatCard {
                            SectionTitle(stringResource(R.string.notif_top_apps))
                            n.topApps.forEach { (pkg, count) ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    AppIcon(pkg, 36.dp)
                                    Text(rememberAppInfo(pkg)?.label ?: pkg, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                                    Text("$count", style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Battery

@Composable
private fun BatteryTab(vm: StatisticsViewModel, locale: Locale) {
    val recap by vm.battery.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val b = recap

    LazyColumn(Modifier.fillMaxSize(), contentPadding = TabPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (b == null) { item { LinearProgressIndicator(Modifier.fillMaxWidth()) }; return@LazyColumn }
        b.firstDataDay?.let { d -> item { CoverageBanner(stringResource(R.string.battery_since, DateFormats.mediumDate(d, locale))) } }
        item {
            StatCard {
                if (b.chargeEvents == 0) {
                    Text(stringResource(R.string.battery_none), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(stringResource(R.string.battery_charge_events, b.chargeEvents), style = MaterialTheme.typography.headlineSmall)
                    b.perDay?.let { Text(stringResource(R.string.battery_avg_per_day, it), style = MaterialTheme.typography.bodyMedium) }
                    b.avgChargeMs?.let { Text(stringResource(R.string.battery_avg_duration, durationText(it)), style = MaterialTheme.typography.bodyMedium) }
                }
                b.lowestLevel?.let { Text(stringResource(R.string.battery_lowest, it), style = MaterialTheme.typography.bodyMedium) }
                b.highestLevel?.let { Text(stringResource(R.string.battery_highest, it), style = MaterialTheme.typography.bodyMedium) }
            }
        }
        if (b.chargeEvents > 0) item {
            StatCard {
                SectionTitle(stringResource(R.string.battery_chart))
                BarChart(
                    values = b.chart.map { it.value },
                    labels = chartLabels(b.chart, period, locale),
                    formatValue = { it.toString() },
                    labelStride = chartLabelStride(b.chart.size),
                )
            }
        }
        item { NoteText(stringResource(R.string.battery_note)) }
    }
}
