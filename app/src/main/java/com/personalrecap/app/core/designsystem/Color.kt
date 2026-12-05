package com.personalrecap.app.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private val Violet40 = Color(0xFF5B3EE6)
private val Violet80 = Color(0xFFC9BEFF)
private val Pink40 = Color(0xFFB4236B)
private val Pink80 = Color(0xFFFFB0D0)
private val Amber40 = Color(0xFF7A5900)
private val Amber80 = Color(0xFFFFD35F)

/** Fallback palettes for devices without Material You (API < 31) or when it is disabled. */
val LightRecapColors = lightColorScheme(
    primary = Violet40, onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DEFF), onPrimaryContainer = Color(0xFF1B0063),
    secondary = Pink40, onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E6), onSecondaryContainer = Color(0xFF3E001F),
    tertiary = Amber40, onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDF9B), onTertiaryContainer = Color(0xFF251A00),
    background = Color(0xFFFFFBFF), onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFBFF), onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE7E0EC), onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF7A757F),
)

val DarkRecapColors = darkColorScheme(
    primary = Violet80, onPrimary = Color(0xFF2F009D),
    primaryContainer = Color(0xFF4424C9), onPrimaryContainer = Color(0xFFE6DEFF),
    secondary = Pink80, onSecondary = Color(0xFF650035),
    secondaryContainer = Color(0xFF8D0B55), onSecondaryContainer = Color(0xFFFFD9E6),
    tertiary = Amber80, onTertiary = Color(0xFF3F2E00),
    tertiaryContainer = Color(0xFF5B4300), onTertiaryContainer = Color(0xFFFFDF9B),
    background = Color(0xFF141218), onBackground = Color(0xFFE6E1E6),
    surface = Color(0xFF141218), onSurface = Color(0xFFE6E1E6),
    surfaceVariant = Color(0xFF49454F), onSurfaceVariant = Color(0xFFCAC4D0),
    outline = Color(0xFF948F99),
)
