package com.personalrecap.app.feature.widgets.glance

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.personalrecap.app.app.DeepLinks
import com.personalrecap.app.core.datastore.UserPreferencesRepository
import com.personalrecap.app.core.model.ThemeMode
import com.personalrecap.app.feature.widgets.Swatch
import com.personalrecap.app.feature.widgets.WidgetColors
import com.personalrecap.app.feature.widgets.WidgetKind
import com.personalrecap.app.feature.widgets.WidgetModel
import com.personalrecap.app.feature.widgets.WidgetModelBuilder
import com.personalrecap.app.feature.widgets.WidgetPreferencesRepository
import com.personalrecap.app.feature.widgets.WidgetRepository
import com.personalrecap.app.feature.widgets.WidgetStyle
import com.personalrecap.app.feature.widgets.LocaleContext
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/** Glance widgets are not Hilt-injectable, so they reach the graph through an entry point. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun widgetRepository(): WidgetRepository
    fun widgetPrefs(): WidgetPreferencesRepository
    fun userPrefs(): UserPreferencesRepository
}

class WidgetPalette(
    val background: ColorProvider,
    val text: ColorProvider,
    val secondary: ColorProvider,
    val accent: ColorProvider,
    val soft: ColorProvider,
)

@Composable
private fun rememberPalette(style: WidgetStyle, mode: ThemeMode): WidgetPalette {
    if (style == WidgetStyle.DYNAMIC) {
        // Material You on Android 12+, baseline Material colors before that (and light/dark by system).
        val c = GlanceTheme.colors
        return WidgetPalette(c.widgetBackground, c.onSurface, c.onSurfaceVariant, c.primary, c.primaryContainer)
    }
    val light = WidgetColors.swatch(style, false)!!
    val dark = WidgetColors.swatch(style, true)!!
    fun pick(sel: (Swatch) -> androidx.compose.ui.graphics.Color): ColorProvider = when (mode) {
        ThemeMode.SYSTEM -> DayNightColorProvider(sel(light), sel(dark))
        ThemeMode.LIGHT -> DayNightColorProvider(sel(light), sel(light))
        ThemeMode.DARK -> DayNightColorProvider(sel(dark), sel(dark))
    }
    return WidgetPalette(pick { it.bg }, pick { it.text }, pick { it.secondary }, pick { it.accent }, pick { it.soft })
}

// ------------------------------------------------------------------ base widget

abstract class BaseRecapWidget(private val kind: WidgetKind) : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext
        val entry = EntryPointAccessors.fromApplication(app, WidgetEntryPoint::class.java)
        val prefs = entry.widgetPrefs().current()
        val localized = LocaleContext.wrap(app, entry.userPrefs().current().language)
        val locale = localized.resources.configuration.locales[0]
        val snapshot = entry.widgetRepository().snapshot(kind.fixedPeriod ?: prefs.period, kind.topApps)
        val model = WidgetModelBuilder.build(kind, localized, snapshot, locale)
        val tap = actionStartActivity(DeepLinks.intent(app, kind.route))

        provideContent {
            GlanceTheme {
                val palette = rememberPalette(prefs.style, prefs.mode)
                Box(
                    GlanceModifier.fillMaxSize().appWidgetBackground().background(palette.background)
                        .cornerRadius(24.dp).padding(14.dp).clickable(tap),
                ) { WidgetRenderer(kind, model, palette) }
            }
        }
    }
}

class SmallWidget : BaseRecapWidget(WidgetKind.SMALL)
class MediumWidget : BaseRecapWidget(WidgetKind.MEDIUM)
class LargeWidget : BaseRecapWidget(WidgetKind.LARGE)
class WeeklyRecapWidget : BaseRecapWidget(WidgetKind.WEEKLY)
class YearlyRecapWidget : BaseRecapWidget(WidgetKind.YEARLY)
class TrendWidget : BaseRecapWidget(WidgetKind.TREND)

class SmallWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = SmallWidget() }
class MediumWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MediumWidget() }
class LargeWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = LargeWidget() }
class WeeklyRecapWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = WeeklyRecapWidget() }
class YearlyRecapWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = YearlyRecapWidget() }
class TrendWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TrendWidget() }

fun receiverClassFor(kind: WidgetKind): Class<*> = when (kind) {
    WidgetKind.SMALL -> SmallWidgetReceiver::class.java
    WidgetKind.MEDIUM -> MediumWidgetReceiver::class.java
    WidgetKind.LARGE -> LargeWidgetReceiver::class.java
    WidgetKind.WEEKLY -> WeeklyRecapWidgetReceiver::class.java
    WidgetKind.YEARLY -> YearlyRecapWidgetReceiver::class.java
    WidgetKind.TREND -> TrendWidgetReceiver::class.java
}

/** Refreshes every placed widget. Called after each background sync and after style changes. */
@Singleton
class WidgetUpdater @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun updateAll() {
        val widgets: List<GlanceAppWidget> = listOf(
            SmallWidget(), MediumWidget(), LargeWidget(), WeeklyRecapWidget(), YearlyRecapWidget(), TrendWidget(),
        )
        for (w in widgets) {
            try {
                w.updateAll(context) // no-op when no instance is placed
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // one broken widget must not stop the others
            }
        }
    }
}

// ------------------------------------------------------------------ rendering

private fun style(color: ColorProvider, size: Int, bold: Boolean = false) =
    TextStyle(color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)

@Composable
private fun WidgetRenderer(kind: WidgetKind, m: WidgetModel, p: WidgetPalette) {
    if (m.message != null) {
        Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Text(m.title, style = style(p.secondary, 11), maxLines = 1)
            Spacer(GlanceModifier.height(6.dp))
            Text(m.message, style = style(p.text, 13, bold = true), maxLines = 4)
        }
        return
    }
    when (kind) {
        WidgetKind.SMALL -> Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Text(m.title, style = style(p.secondary, 11), maxLines = 1)
            Text(m.big.orEmpty(), style = style(p.text, 26, bold = true), maxLines = 1)
            m.sub?.let { Text(it, style = style(p.secondary, 11), maxLines = 2) }
        }

        WidgetKind.MEDIUM -> Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                Text(m.title, style = style(p.secondary, 11), maxLines = 1)
                Text(m.big.orEmpty(), style = style(p.text, 28, bold = true), maxLines = 1)
                m.sub?.let { Text(it, style = style(p.secondary, 11), maxLines = 2) }
            }
            m.apps.firstOrNull()?.let { app ->
                Spacer(GlanceModifier.width(10.dp))
                Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    app.icon?.let { Image(ImageProvider(it), contentDescription = null, modifier = GlanceModifier.size(36.dp)) }
                    Text(app.label, style = style(p.text, 12, bold = true), maxLines = 1)
                    Text(app.value, style = style(p.accent, 12), maxLines = 1)
                }
            }
        }

        WidgetKind.LARGE -> Column(GlanceModifier.fillMaxSize()) {
            Text(m.title, style = style(p.secondary, 11), maxLines = 1)
            Text(m.big.orEmpty(), style = style(p.text, 30, bold = true), maxLines = 1)
            m.sub?.let { Text(it, style = style(p.secondary, 11), maxLines = 1) }
            Spacer(GlanceModifier.height(8.dp))
            Bars(m.bars, m.barLabels, p, 64.dp)
            Spacer(GlanceModifier.height(8.dp))
            m.apps.forEach { AppLine(it.label, it.value, it.icon, p) }
            m.rows.forEach { (label, value) ->
                Spacer(GlanceModifier.height(4.dp))
                Row(GlanceModifier.fillMaxWidth()) {
                    Text(label, GlanceModifier.defaultWeight(), style(p.secondary, 11), 1)
                    Text(value, style = style(p.text, 11, bold = true), maxLines = 1)
                }
            }
        }

        WidgetKind.WEEKLY, WidgetKind.YEARLY -> Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                Text(m.title, style = style(p.secondary, 11), maxLines = 1)
                Text(m.big.orEmpty(), style = style(p.text, 26, bold = true), maxLines = 1)
                (m.notes.firstOrNull() ?: m.sub)?.let { Text(it, style = style(p.accent, 11), maxLines = 2) }
            }
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                m.rows.take(2).forEach { (label, value) ->
                    Text(label, style = style(p.secondary, 10), maxLines = 1)
                    Text(value, style = style(p.text, 11, bold = true), maxLines = 1)
                }
                m.apps.firstOrNull()?.let { AppLine(it.label, it.value, it.icon, p) }
            }
        }

        WidgetKind.TREND -> Column(GlanceModifier.fillMaxSize()) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(m.title, GlanceModifier.defaultWeight(), style(p.secondary, 11), 1)
                Text(m.big.orEmpty(), style = style(p.text, 16, bold = true), maxLines = 1)
            }
            Spacer(GlanceModifier.height(6.dp))
            Bars(m.bars, m.barLabels, p, 56.dp)
            m.sub?.let { Text(it, style = style(p.secondary, 10), maxLines = 1) }
        }
    }
}

@Composable
private fun AppLine(label: String, value: String, icon: android.graphics.Bitmap?, p: WidgetPalette) {
    Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Image(ImageProvider(it), contentDescription = null, modifier = GlanceModifier.size(22.dp)) }
        Spacer(GlanceModifier.width(6.dp))
        Text(label, GlanceModifier.defaultWeight(), style(p.text, 12), 1)
        Text(value, style = style(p.accent, 12, bold = true), maxLines = 1)
    }
}

/** Bar chart from plain boxes (Glance has no Canvas). A null value is a thin "no data" marker. */
@Composable
private fun Bars(values: List<Long?>, labels: List<String>, p: WidgetPalette, height: Dp) {
    if (values.isEmpty()) return
    val max = (values.filterNotNull().maxOrNull() ?: 0L).coerceAtLeast(1L)
    val gap = if (values.size > 14) 1.dp else 2.dp
    Column(GlanceModifier.fillMaxWidth()) {
        Row(GlanceModifier.fillMaxWidth().height(height), verticalAlignment = Alignment.Bottom) {
            values.forEach { v ->
                Box(GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = gap), contentAlignment = Alignment.BottomCenter) {
                    val h = if (v == null) 2.dp else maxOf(3.dp, height * (v.toFloat() / max))
                    Box(GlanceModifier.fillMaxWidth().height(h).background(if (v == null) p.soft else p.accent)) {}
                }
            }
        }
        if (labels.size == values.size) {
            Row(GlanceModifier.fillMaxWidth()) {
                labels.forEach { l ->
                    Box(GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                        Text(l, style = style(p.secondary, 9), maxLines = 1)
                    }
                }
            }
        }
    }
}
