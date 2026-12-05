package com.personalrecap.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalrecap.app.R
import com.personalrecap.app.core.common.DateFormats
import com.personalrecap.app.core.common.durationText
import com.personalrecap.app.core.common.formatDuration
import com.personalrecap.app.core.designsystem.AppIcon
import com.personalrecap.app.core.designsystem.BarChart
import com.personalrecap.app.core.designsystem.CoverageBanner
import com.personalrecap.app.core.designsystem.EmptyState
import com.personalrecap.app.core.designsystem.PeriodChips
import com.personalrecap.app.core.designsystem.RecapGradients
import com.personalrecap.app.core.designsystem.SectionTitle
import com.personalrecap.app.core.designsystem.StatCard
import com.personalrecap.app.core.designsystem.periodLabel
import com.personalrecap.app.core.designsystem.rememberAppInfo
import com.personalrecap.app.domain.model.DataState
import com.personalrecap.app.domain.model.Overview
import com.personalrecap.app.domain.model.Period
import com.personalrecap.app.feature.settings.launchFirstAvailable
import java.time.LocalTime
import kotlin.math.abs

@Composable
fun HomeScreen(
    onOpenStory: (Period) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val period by viewModel.period.collectAsStateWithLifecycle()
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    val greeting = remember {
        when (LocalTime.now().hour) {
            in 5..11 -> R.string.greeting_morning
            in 12..16 -> R.string.greeting_afternoon
            in 17..21 -> R.string.greeting_evening
            else -> R.string.greeting_night
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(greeting), style = MaterialTheme.typography.headlineLarge)
                Text(
                    stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PeriodChips(period, viewModel::setPeriod)
                overview?.let {
                    Text(
                        "${DateFormats.mediumDate(it.range.fromDay, locale)} – ${DateFormats.mediumDate(it.range.toDay, locale)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        val o = overview
        when {
            o == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            o.state == DataState.NO_PERMISSION -> item {
                EmptyState(
                    title = stringResource(R.string.state_no_permission_title),
                    body = stringResource(R.string.state_no_permission_body),
                    actionLabel = stringResource(R.string.permission_open_settings),
                    onAction = { launchFirstAvailable(context, viewModel.usageAccessIntents()) },
                )
            }
            o.state == DataState.COLLECTING -> item {
                EmptyState(
                    title = stringResource(R.string.state_collecting_title),
                    body = stringResource(R.string.state_collecting_body),
                )
            }
            else -> homeContent(o, locale, onOpenStory)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.homeContent(
    o: Overview,
    locale: java.util.Locale,
    onOpenStory: (Period) -> Unit,
) {
    if (o.collectionPaused) item { CoverageBanner(stringResource(R.string.collection_paused)) }
    if (o.coveragePartial && o.firstDataDay != null) {
        item { CoverageBanner(stringResource(R.string.coverage_partial, DateFormats.mediumDate(o.firstDataDay, locale))) }
    }

    item { HeroCard(o) }

    item {
        StatCard {
            SectionTitle(stringResource(R.string.home_chart_title))
            val context = LocalContext.current
            BarChart(
                values = o.chart.map { it.value },
                labels = chartLabels(o.chart, o.period, locale),
                formatValue = { context.formatDuration(it) },
                labelStride = chartLabelStride(o.chart.size),
            )
        }
    }

    o.topApp?.let { top ->
        item {
            StatCard {
                SectionTitle(stringResource(R.string.home_top_app))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppIcon(top.packageName, 52.dp)
                    Column {
                        Text(rememberAppInfo(top.packageName)?.label ?: top.packageName, style = MaterialTheme.typography.titleLarge)
                        val share = if (o.totalMs > 0) (top.totalMs * 100 / o.totalMs).toInt() else 0
                        Text(
                            stringResource(R.string.home_top_app_share, durationText(top.totalMs), share),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(stringResource(R.string.home_quick_recaps))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Period.entries.forEachIndexed { i, p ->
                    Box(
                        Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(20.dp))
                            .background(RecapGradients.forIndex(i)).clickable { onOpenStory(p) }.padding(12.dp),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        Text(periodLabel(p), style = MaterialTheme.typography.titleMedium, color = androidx.compose.ui.graphics.Color.White)
                    }
                }
            }
        }
    }

    item {
        StatCard {
            SectionTitle(stringResource(R.string.home_insights))
            o.highestDay?.let { InsightRow(stringResource(R.string.insight_highest_day), "${DateFormats.shortDay(it.epochDay, locale)} · ${durationText(it.screenTimeMs)}") }
            o.lowestDay?.let { InsightRow(stringResource(R.string.insight_lowest_day), "${DateFormats.shortDay(it.epochDay, locale)} · ${durationText(it.screenTimeMs)}") }
            o.weekdayAvgMs?.let { InsightRow(stringResource(R.string.insight_weekdays), durationText(it)) }
            o.weekendAvgMs?.let { InsightRow(stringResource(R.string.insight_weekend), durationText(it)) }
            // Unavailable is shown explicitly, never as 0.
            InsightRow(stringResource(R.string.insight_unlocks), o.unlockAvg?.toString() ?: stringResource(R.string.unavailable))
        }
    }
}

@Composable
private fun HeroCard(o: Overview) {
    val brush = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.secondaryContainer))
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(brush).padding(22.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.home_total_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(durationText(o.totalMs), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            o.averageMs?.let {
                Text(stringResource(R.string.home_daily_average, durationText(it)), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            o.changePercent?.let { c ->
                Text(
                    when {
                        c > 0 -> stringResource(R.string.home_change_up, abs(c))
                        c < 0 -> stringResource(R.string.home_change_down, abs(c))
                        else -> stringResource(R.string.home_change_same)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun InsightRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}
