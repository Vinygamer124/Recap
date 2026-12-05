package com.personalrecap.app.feature.recap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalrecap.app.R
import com.personalrecap.app.core.common.DateFormats
import com.personalrecap.app.core.common.formatDuration
import com.personalrecap.app.core.database.entity.MilestoneEntity
import com.personalrecap.app.core.designsystem.AppIcon
import com.personalrecap.app.core.designsystem.RecapGradients
import com.personalrecap.app.core.designsystem.ShareBar
import com.personalrecap.app.core.designsystem.rememberAppInfo
import com.personalrecap.app.core.model.DataAvailability
import com.personalrecap.app.core.model.MilestoneType
import com.personalrecap.app.domain.model.DataState
import com.personalrecap.app.domain.model.DayPart
import com.personalrecap.app.domain.model.Period
import com.personalrecap.app.domain.model.RecapData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

private enum class Story { INTRO, TOTAL, TOP_APP, TOP_APPS, PEAK, DAYPART, NOTIFICATIONS, HABITS, MILESTONES, OUTRO }

@Composable
fun RecapScreen(onClose: () -> Unit, viewModel: RecapViewModel = hiltViewModel()) {
    val recap by viewModel.recap.collectAsStateWithLifecycle()
    val data = recap
    val white = Color.White

    when {
        data == null -> Box(Modifier.fillMaxSize().background(RecapGradients.forIndex(0)))
        data.overview.state != DataState.READY -> Box(
            Modifier.fillMaxSize().background(RecapGradients.forIndex(0)).systemBarsPadding().padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.story_empty_title), style = MaterialTheme.typography.headlineMedium, color = white)
                Text(stringResource(R.string.state_collecting_body), style = MaterialTheme.typography.bodyLarge, color = white, textAlign = TextAlign.Center)
                TextButton(onClick = onClose) { Text(stringResource(R.string.story_close), color = white) }
            }
        }
        else -> Stories(data, onClose)
    }
}

@Composable
private fun Stories(data: RecapData, onClose: () -> Unit) {
    val stories = remember(data.overview.highestDay, data.milestones.size) {
        buildList {
            add(Story.INTRO); add(Story.TOTAL)
            if (data.overview.topApp != null) { add(Story.TOP_APP); add(Story.TOP_APPS) }
            if (data.overview.highestDay != null) add(Story.PEAK)
            if (data.habits.hasData) add(Story.DAYPART)
            add(Story.NOTIFICATIONS); add(Story.HABITS); add(Story.MILESTONES); add(Story.OUTRO)
        }
    }
    val pager = rememberPagerState(pageCount = { stories.size })
    val scope = rememberCoroutineScope()

    Box(
        Modifier.fillMaxSize().pointerInput(stories.size) {
            detectTapGestures { o ->
                scope.launch {
                    if (o.x < size.width / 3f) { if (pager.currentPage > 0) pager.animateScrollToPage(pager.currentPage - 1) }
                    else if (pager.currentPage < stories.lastIndex) pager.animateScrollToPage(pager.currentPage + 1)
                }
            }
        }
    ) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            Box(Modifier.fillMaxSize().background(RecapGradients.forIndex(page)).systemBarsPadding().padding(horizontal = 28.dp, vertical = 56.dp)) {
                val active = pager.currentPage == page
                when (stories[page]) {
                    Story.INTRO -> IntroPage(data)
                    Story.TOTAL -> TotalPage(data, active)
                    Story.TOP_APP -> TopAppPage(data, active)
                    Story.TOP_APPS -> TopAppsPage(data)
                    Story.PEAK -> PeakPage(data)
                    Story.DAYPART -> DayPartPage(data)
                    Story.NOTIFICATIONS -> NotificationsPage(data)
                    Story.HABITS -> HabitsPage(data)
                    Story.MILESTONES -> MilestonesPage(data)
                    Story.OUTRO -> OutroPage(data, onReplay = { scope.launch { pager.animateScrollToPage(0) } })
                }
            }
        }
        // Progress segments + close, drawn over every page.
        Column(Modifier.fillMaxWidth().systemBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                stories.indices.forEach { i ->
                    Box(
                        Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = if (i <= pager.currentPage) 0.95f else 0.3f))
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.story_close), tint = Color.White)
                }
            }
        }
    }
}

// ------------------------------------------------------------ helpers

@Composable
private fun StoryColumn(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        content = content,
    )
}

@Composable private fun Big(text: String) = Text(text, style = MaterialTheme.typography.displayMedium, color = Color.White)
@Composable private fun Title(text: String) = Text(text, style = MaterialTheme.typography.titleLarge, color = Color.White.copy(alpha = 0.9f))
@Composable private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, color = Color.White)

/** Animates 0 -> target when the page becomes the current one. */
@Composable
private fun countUp(target: Long, active: Boolean): Long {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(active, target) {
        if (active) {
            anim.snapTo(0f)
            anim.animateTo(target.toFloat(), tween(1300, easing = FastOutSlowInEasing))
        } else anim.snapTo(target.toFloat())
    }
    return anim.value.toLong()
}

@Composable
private fun periodIntro(p: Period) = stringResource(
    when (p) {
        Period.WEEK -> R.string.story_intro_week
        Period.MONTH -> R.string.story_intro_month
        Period.YEAR -> R.string.story_intro_year
    }
)

@Composable private fun locale(): Locale = LocalConfiguration.current.locales[0]

// ------------------------------------------------------------ pages

@Composable
private fun IntroPage(d: RecapData) = StoryColumn {
    Text(periodIntro(d.period), style = MaterialTheme.typography.displaySmall, color = Color.White)
    Body(stringResource(R.string.story_intro_sub))
    val o = d.overview
    if (o.coveragePartial && o.firstDataDay != null) {
        Text(
            stringResource(R.string.story_partial, DateFormats.mediumDate(o.firstDataDay, locale())),
            style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun TotalPage(d: RecapData, active: Boolean) = StoryColumn {
    val context = LocalContext.current
    val o = d.overview
    Title(stringResource(R.string.story_total_title))
    Big(context.formatDuration(countUp(o.totalMs, active)))
    Title(stringResource(R.string.story_total_sub))
    o.averageMs?.let { Body(stringResource(R.string.story_avg, context.formatDuration(it))) }
    o.changePercent?.takeIf { it != 0 }?.let {
        Body(stringResource(if (it > 0) R.string.story_change_up else R.string.story_change_down, abs(it)))
    }
}

@Composable
private fun TopAppPage(d: RecapData, active: Boolean) = StoryColumn {
    val top = d.overview.topApp ?: return@StoryColumn
    val context = LocalContext.current
    Title(stringResource(R.string.story_top_app_title))
    AppIcon(top.packageName, 96.dp)
    Big(rememberAppInfo(top.packageName)?.label ?: top.packageName)
    val share = if (d.overview.totalMs > 0) (top.totalMs * 100 / d.overview.totalMs).toInt() else 0
    Body(stringResource(R.string.story_top_app_time, context.formatDuration(countUp(top.totalMs, active)), share))
}

@Composable
private fun TopAppsPage(d: RecapData) = StoryColumn {
    val context = LocalContext.current
    Title(stringResource(R.string.story_top_apps_title))
    val max = d.topApps.firstOrNull()?.summary?.totalMs?.coerceAtLeast(1L) ?: 1L
    d.topApps.forEach { app ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("${app.rank}", style = MaterialTheme.typography.titleLarge, color = Color.White)
            AppIcon(app.summary.packageName, 40.dp)
            Column(Modifier.weight(1f)) {
                ShareBar(
                    rememberAppInfo(app.summary.packageName)?.label ?: app.summary.packageName,
                    context.formatDuration(app.summary.totalMs),
                    app.summary.totalMs.toFloat() / max,
                )
            }
        }
    }
}

@Composable
private fun PeakPage(d: RecapData) = StoryColumn {
    val day = d.overview.highestDay ?: return@StoryColumn
    val context = LocalContext.current
    val loc = locale()
    Title(stringResource(R.string.story_peak_title))
    Big(context.formatDuration(day.screenTimeMs))
    Body(DateFormats.shortDay(day.epochDay, loc))
    if (d.period == Period.YEAR) {
        d.overview.busiestMonth?.let { (ym, ms) ->
            Body(stringResource(R.string.story_peak_month, DateFormats.monthYear(ym, loc), context.formatDuration(ms)))
        }
    }
}

@Composable
private fun DayPartPage(d: RecapData) = StoryColumn {
    val top = d.habits.dayParts.maxByOrNull { it.value }?.takeIf { it.value > 0 } ?: return@StoryColumn
    Title(stringResource(R.string.story_daypart_title))
    Big(
        stringResource(
            when (top.key) {
                DayPart.MORNING -> R.string.daypart_morning_short
                DayPart.AFTERNOON -> R.string.daypart_afternoon_short
                DayPart.EVENING -> R.string.daypart_evening_short
                DayPart.NIGHT -> R.string.daypart_night_short
            }
        )
    )
    d.habits.topHours.firstOrNull()?.let { (h, _) ->
        Body(stringResource(R.string.story_peak_hour, stringResource(R.string.hour_range, h, (h + 1) % 24)))
    }
}

@Composable
private fun NotificationsPage(d: RecapData) = StoryColumn {
    val n = d.notifications
    Title(stringResource(R.string.story_notif_title))
    if (n.availability != DataAvailability.AVAILABLE && !n.hasData) {
        Body(stringResource(R.string.story_notif_unavailable))
    } else {
        Big(stringResource(R.string.story_notif_total, n.total))
        n.topApps.firstOrNull()?.let { (pkg, count) ->
            Body(stringResource(R.string.story_notif_top, rememberAppInfo(pkg)?.label ?: pkg, count))
        }
    }
}

@Composable
private fun HabitsPage(d: RecapData) = StoryColumn {
    Title(stringResource(R.string.story_habits_title))
    // Each metric is shown only when it was really recorded; otherwise it says so explicitly.
    Body(d.overview.unlockAvg?.let { stringResource(R.string.story_unlocks, it) } ?: "${stringResource(R.string.unlocks_title)}: ${stringResource(R.string.unavailable)}")
    Body(
        if (d.battery.chargeEvents > 0) stringResource(R.string.story_charges, d.battery.chargeEvents)
        else stringResource(R.string.battery_none)
    )
}

@Composable
private fun milestoneText(m: MilestoneEntity): String? {
    val context = LocalContext.current
    val loc = locale()
    return when (m.type) {
        MilestoneType.FIRST_TRACKED_DAY -> m.epochDay?.let { stringResource(R.string.milestone_first_day, DateFormats.mediumDate(it, loc)) }
        MilestoneType.LONGEST_USAGE_DAY -> if (m.epochDay != null && m.value != null)
            stringResource(R.string.milestone_longest_day, context.formatDuration(m.value), DateFormats.mediumDate(m.epochDay, loc)) else null
        MilestoneType.MOST_ACTIVE_MONTH -> if (m.epochDay != null && m.value != null)
            stringResource(
                R.string.milestone_active_month,
                java.time.LocalDate.ofEpochDay(m.epochDay).let { DateFormats.monthYear(it.year * 100 + it.monthValue, loc) },
                context.formatDuration(m.value),
            ) else null
        MilestoneType.MOST_USED_APP -> if (m.packageName != null && m.value != null)
            stringResource(R.string.milestone_top_app, rememberAppInfo(m.packageName)?.label ?: m.packageName, context.formatDuration(m.value)) else null
        MilestoneType.LONGEST_STREAK -> if (m.epochDay != null && m.value != null)
            stringResource(R.string.milestone_streak, m.value.toInt(), DateFormats.mediumDate(m.epochDay, loc)) else null
    }
}

@Composable
private fun MilestonesPage(d: RecapData) = StoryColumn {
    Title(stringResource(R.string.story_milestones_title))
    val ordered = d.milestones.sortedBy { it.type.ordinal }
    val texts = ordered.mapNotNull { milestoneText(it) }
    if (texts.isEmpty()) Body(stringResource(R.string.story_milestones_none))
    else texts.forEach { Body(it) }
}

@Composable
private fun OutroPage(d: RecapData, onReplay: () -> Unit) = StoryColumn {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val loc = locale()
    val o = d.overview

    Text(stringResource(R.string.story_outro_title), style = MaterialTheme.typography.displaySmall, color = Color.White, textAlign = TextAlign.Center)

    // Build the card text from the same real numbers as the story; unavailable metrics are omitted.
    val title = periodIntro(d.period)
    val sub = o.averageMs?.let { stringResource(R.string.story_avg, context.formatDuration(it)) } ?: ""
    val topLabel = o.topApp?.let { rememberAppInfo(it.packageName)?.label ?: it.packageName }
    val topLine = o.topApp?.let { stringResource(R.string.story_top_app_time, context.formatDuration(it.totalMs), if (o.totalMs > 0) (it.totalMs * 100 / o.totalMs).toInt() else 0) }
    val footer = stringResource(R.string.share_footer)
    val chooser = stringResource(R.string.share_chooser)
    val partial = if (o.coveragePartial && o.firstDataDay != null) stringResource(R.string.story_partial, DateFormats.mediumDate(o.firstDataDay, loc)) else null

    Button(
        enabled = !busy,
        onClick = {
            busy = true
            scope.launch {
                val lines = buildList {
                    if (topLabel != null) add(topLabel)
                    if (topLine != null) add(topLine)
                    if (partial != null) add(partial)
                }
                val file = withContext(Dispatchers.Default) {
                    ShareCardRenderer.render(context, ShareCardContent(title, context.formatDuration(o.totalMs), sub, lines, footer))
                }
                context.startActivity(ShareCardRenderer.shareIntent(context, file, chooser))
                busy = false
            }
        },
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF4C2BD9)),
    ) {
        Icon(Icons.Default.Share, contentDescription = null)
        Text(stringResource(R.string.story_share), modifier = Modifier.padding(start = 8.dp))
    }
    TextButton(onClick = onReplay) { Text(stringResource(R.string.story_replay), color = Color.White) }
}
