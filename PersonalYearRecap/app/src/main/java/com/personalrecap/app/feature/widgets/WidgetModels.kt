package com.personalrecap.app.feature.widgets

import android.graphics.Bitmap
import com.personalrecap.app.core.model.ThemeMode
import com.personalrecap.app.domain.model.Overview
import com.personalrecap.app.domain.model.Period

enum class WidgetKind(val route: String, val fixedPeriod: Period?, val topApps: Int) {
    SMALL("home", null, 0),        // 2x2
    MEDIUM("home", null, 1),       // 4x2
    LARGE("statistics", null, 3),  // 4x4
    WEEKLY("story/WEEK", Period.WEEK, 1),
    YEARLY("story/YEAR", Period.YEAR, 1),
    TREND("statistics", null, 0),
}

enum class WidgetStyle { DYNAMIC, VIOLET, TEAL, SUNSET }

data class WidgetPrefs(
    val style: WidgetStyle = WidgetStyle.DYNAMIC,
    val mode: ThemeMode = ThemeMode.SYSTEM,
    /** Period for widgets that are not fixed to week/year. */
    val period: Period = Period.WEEK,
)

data class WidgetApp(val packageName: String, val label: String, val icon: Bitmap?, val totalMs: Long)

data class WidgetSnapshot(val period: Period, val overview: Overview, val topApps: List<WidgetApp>)

data class WidgetAppLine(val label: String, val icon: Bitmap?, val value: String)

/** Fully formatted, renderer-independent content (used by Glance widgets and the in-app preview). */
data class WidgetModel(
    val title: String,
    /** Set instead of data when there is nothing to show yet (no permission / still collecting). */
    val message: String?,
    val big: String?,
    val sub: String?,
    val apps: List<WidgetAppLine>,
    val bars: List<Long?>,
    val barLabels: List<String>,
    val rows: List<Pair<String, String>>,
    val notes: List<String>,
)
