package com.personalrecap.app.feature.widgets

import androidx.compose.ui.graphics.Color

data class Swatch(val bg: Color, val text: Color, val secondary: Color, val accent: Color, val soft: Color)

/** Static palettes shared by the Glance widgets and the in-app preview. DYNAMIC has none (theme-driven). */
object WidgetColors {
    private val violetLight = Swatch(Color(0xFFF6F2FF), Color(0xFF1C1B1F), Color(0xFF49454F), Color(0xFF5B3EE6), Color(0xFFE0D7FF))
    private val violetDark = Swatch(Color(0xFF211A3A), Color(0xFFEDE7FF), Color(0xFFCAC4D0), Color(0xFFC9BEFF), Color(0xFF3A2D6B))
    private val tealLight = Swatch(Color(0xFFEAF7F5), Color(0xFF14201F), Color(0xFF3F4948), Color(0xFF0F766E), Color(0xFFCDEDE8))
    private val tealDark = Swatch(Color(0xFF10302D), Color(0xFFE0F5F2), Color(0xFFB7CCC9), Color(0xFF7DD9CE), Color(0xFF1F4A45))
    private val sunsetLight = Swatch(Color(0xFFFFF1EA), Color(0xFF2A1812), Color(0xFF55433C), Color(0xFFC2410C), Color(0xFFFFD9C7))
    private val sunsetDark = Swatch(Color(0xFF3A1F18), Color(0xFFFFE9E0), Color(0xFFE0C4BA), Color(0xFFFFB38F), Color(0xFF5A2E22))

    fun swatch(style: WidgetStyle, dark: Boolean): Swatch? = when (style) {
        WidgetStyle.DYNAMIC -> null
        WidgetStyle.VIOLET -> if (dark) violetDark else violetLight
        WidgetStyle.TEAL -> if (dark) tealDark else tealLight
        WidgetStyle.SUNSET -> if (dark) sunsetDark else sunsetLight
    }
}
