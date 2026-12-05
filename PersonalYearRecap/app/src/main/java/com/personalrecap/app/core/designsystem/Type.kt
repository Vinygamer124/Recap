package com.personalrecap.app.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.personalrecap.app.R

/** Bundled Be Vietnam Pro (OFL). Full Vietnamese diacritics support. */
val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_light, FontWeight.Light),
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_semi_bold, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
    Font(R.font.be_vietnam_pro_extra_bold, FontWeight.ExtraBold),
    Font(R.font.be_vietnam_pro_black, FontWeight.Black),
)

private fun style(weight: FontWeight, size: Int, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = BeVietnamPro,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp,
)

val RecapTypography = Typography(
    // Big numbers for stats / stories.
    displayLarge = style(FontWeight.Black, 64, 72, -1.5),
    displayMedium = style(FontWeight.ExtraBold, 48, 56, -1.0),
    displaySmall = style(FontWeight.ExtraBold, 36, 44, -0.5),
    headlineLarge = style(FontWeight.Bold, 30, 38),
    headlineMedium = style(FontWeight.Bold, 26, 34),
    headlineSmall = style(FontWeight.SemiBold, 22, 30),
    titleLarge = style(FontWeight.SemiBold, 20, 28),
    titleMedium = style(FontWeight.SemiBold, 16, 24, 0.15),
    titleSmall = style(FontWeight.Medium, 14, 20, 0.1),
    bodyLarge = style(FontWeight.Normal, 16, 26, 0.2),
    bodyMedium = style(FontWeight.Normal, 14, 22, 0.2),
    bodySmall = style(FontWeight.Normal, 12, 18, 0.3),
    labelLarge = style(FontWeight.Medium, 14, 20, 0.1),
    labelMedium = style(FontWeight.Medium, 12, 16, 0.4),
    labelSmall = style(FontWeight.Medium, 11, 16, 0.4),
)
