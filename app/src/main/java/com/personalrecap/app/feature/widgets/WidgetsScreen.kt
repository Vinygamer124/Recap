package com.personalrecap.app.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalrecap.app.R
import com.personalrecap.app.core.designsystem.NoteText
import com.personalrecap.app.core.designsystem.PeriodChips
import com.personalrecap.app.core.designsystem.SectionTitle
import com.personalrecap.app.core.designsystem.StatCard
import com.personalrecap.app.core.model.ThemeMode
import com.personalrecap.app.feature.widgets.glance.receiverClassFor

@Composable
fun WidgetsScreen(viewModel: WidgetsViewModel = hiltViewModel()) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val previews by viewModel.previews.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val manager = remember0 { AppWidgetManager.getInstance(context) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPreviews() }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.widgets_title), style = MaterialTheme.typography.headlineLarge)
                NoteText(stringResource(R.string.widgets_intro))
            }
        }

        item {
            StatCard {
                SectionTitle(stringResource(R.string.widgets_style))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetStyle.entries.forEach { s ->
                        FilterChip(prefs.style == s, { viewModel.setStyle(s) }, { Text(stringResource(styleLabel(s))) })
                    }
                }
                if (prefs.style == WidgetStyle.DYNAMIC) {
                    NoteText(stringResource(R.string.widgets_dynamic_note))
                } else {
                    SectionTitle(stringResource(R.string.widgets_mode))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.DARK to R.string.theme_dark)
                            .forEach { (m, label) -> FilterChip(prefs.mode == m, { viewModel.setMode(m) }, { Text(stringResource(label)) }) }
                    }
                }
                SectionTitle(stringResource(R.string.widgets_period))
                PeriodChips(prefs.period, viewModel::setPeriod)
                NoteText(stringResource(R.string.widgets_font_note))
            }
        }

        item { SectionTitle(stringResource(R.string.widgets_available)) }

        val data = previews
        if (data == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        else items(WidgetKind.entries, key = { it.name }) { kind ->
            val snapshot = data.getValue(kind)
            val model = WidgetModelBuilder.build(kind, context, snapshot, locale)
            StatCard {
                Text(stringResource(nameRes(kind)), style = MaterialTheme.typography.titleMedium)
                NoteText(stringResource(R.string.widgets_size, stringResource(sizeRes(kind))))
                NoteText(stringResource(descRes(kind)))
                WidgetPreview(kind, model, prefs)
                if (manager.isRequestPinAppWidgetSupported) {
                    OutlinedButton(onClick = {
                        manager.requestPinAppWidget(ComponentName(context, receiverClassFor(kind)), null, null)
                    }) { Text(stringResource(R.string.widgets_add)) }
                } else {
                    NoteText(stringResource(R.string.widgets_add_unsupported))
                }
            }
        }
    }
}

@Composable
private fun <T> remember0(block: () -> T): T = androidx.compose.runtime.remember { block() }

private fun styleLabel(s: WidgetStyle) = when (s) {
    WidgetStyle.DYNAMIC -> R.string.style_dynamic
    WidgetStyle.VIOLET -> R.string.style_violet
    WidgetStyle.TEAL -> R.string.style_teal
    WidgetStyle.SUNSET -> R.string.style_sunset
}

private fun nameRes(k: WidgetKind) = when (k) {
    WidgetKind.SMALL -> R.string.widget_name_small
    WidgetKind.MEDIUM -> R.string.widget_name_medium
    WidgetKind.LARGE -> R.string.widget_name_large
    WidgetKind.WEEKLY -> R.string.widget_name_weekly
    WidgetKind.YEARLY -> R.string.widget_name_yearly
    WidgetKind.TREND -> R.string.widget_name_trend
}

private fun descRes(k: WidgetKind) = when (k) {
    WidgetKind.SMALL -> R.string.widget_desc_small
    WidgetKind.MEDIUM -> R.string.widget_desc_medium
    WidgetKind.LARGE -> R.string.widget_desc_large
    WidgetKind.WEEKLY -> R.string.widget_desc_weekly
    WidgetKind.YEARLY -> R.string.widget_desc_yearly
    WidgetKind.TREND -> R.string.widget_desc_trend
}

private fun sizeRes(k: WidgetKind) = when (k) {
    WidgetKind.SMALL -> R.string.widget_size_2x2
    WidgetKind.LARGE -> R.string.widget_size_4x4
    else -> R.string.widget_size_4x2
}

// ------------------------------------------------------------------ in-app preview

/** Compose approximation of the widget, fed by the same formatted model as the real Glance widget. */
@Composable
private fun WidgetPreview(kind: WidgetKind, m: WidgetModel, prefs: WidgetPrefs) {
    val dark = when (prefs.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val scheme = MaterialTheme.colorScheme
    val sw = WidgetColors.swatch(prefs.style, dark)
        ?: Swatch(scheme.surfaceContainerHigh, scheme.onSurface, scheme.onSurfaceVariant, scheme.primary, scheme.primaryContainer)
    val (w, h) = when (kind) {
        WidgetKind.SMALL -> 150.dp to 150.dp
        WidgetKind.LARGE -> 300.dp to 300.dp
        else -> 300.dp to 140.dp
    }
    Box(
        Modifier.width(w).height(h).clip(RoundedCornerShape(24.dp)).background(sw.bg).padding(14.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
            Text(m.title, style = MaterialTheme.typography.labelSmall, color = sw.secondary, maxLines = 1)
            if (m.message != null) {
                Text(m.message, style = MaterialTheme.typography.bodyMedium, color = sw.text)
                return@Column
            }
            Text(
                m.big.orEmpty(),
                style = if (kind == WidgetKind.SMALL) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                color = sw.text,
            )
            (if (kind == WidgetKind.WEEKLY || kind == WidgetKind.YEARLY) m.notes.firstOrNull() ?: m.sub else m.sub)
                ?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = sw.secondary, maxLines = 2) }
            if (m.bars.isNotEmpty()) PreviewBars(m.bars, m.barLabels, sw, if (kind == WidgetKind.LARGE) 64.dp else 44.dp)
            m.apps.take(if (kind == WidgetKind.LARGE) 3 else 1).forEach { app ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    app.icon?.let { Image(it.asImageBitmap(), null, Modifier.size(20.dp)) }
                    Text(app.label, style = MaterialTheme.typography.labelMedium, color = sw.text, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(app.value, style = MaterialTheme.typography.labelMedium, color = sw.accent)
                }
            }
            m.rows.take(if (kind == WidgetKind.LARGE) 1 else 2).forEach { (l, v) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(l, style = MaterialTheme.typography.labelSmall, color = sw.secondary, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(v, style = MaterialTheme.typography.labelSmall, color = sw.text, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PreviewBars(values: List<Long?>, labels: List<String>, sw: Swatch, height: Dp) {
    val max = (values.filterNotNull().maxOrNull() ?: 0L).coerceAtLeast(1L)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(height), verticalAlignment = Alignment.Bottom) {
            values.forEach { v ->
                Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 1.dp), contentAlignment = Alignment.BottomCenter) {
                    val h = if (v == null) 2.dp else maxOf(3.dp, height * (v.toFloat() / max))
                    Box(Modifier.fillMaxWidth().height(h).background(if (v == null) sw.soft else sw.accent))
                }
            }
        }
        if (labels.size == values.size) {
            Row(Modifier.fillMaxWidth()) {
                labels.forEach { Text(it, Modifier.weight(1f), color = sw.secondary, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            }
        }
    }
}
