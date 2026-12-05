package com.personalrecap.app.core.common

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.personalrecap.app.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

fun Context.formatDuration(ms: Long): String {
    val totalMin = ms / 60_000L
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 && m > 0 -> getString(R.string.duration_h_m, h, m)
        h > 0 -> getString(R.string.duration_h, h)
        m > 0 -> getString(R.string.duration_m, m)
        ms > 0 -> getString(R.string.duration_lt_1m)
        else -> getString(R.string.duration_m, 0L)
    }
}

@Composable
fun durationText(ms: Long): String = LocalContext.current.formatDuration(ms)

object DateFormats {
    fun shortDay(epochDay: Long, locale: Locale): String =
        DateTimeFormatter.ofPattern("EEE, d MMM", locale).format(LocalDate.ofEpochDay(epochDay))

    fun mediumDate(epochDay: Long, locale: Locale): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(LocalDate.ofEpochDay(epochDay))

    fun monthYear(yearMonth: Int, locale: Locale): String =
        YearMonth.of(yearMonth / 100, yearMonth % 100).format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))

    fun monthShort(yearMonth: Int, locale: Locale): String =
        YearMonth.of(yearMonth / 100, yearMonth % 100).format(DateTimeFormatter.ofPattern("LLL", locale))

    fun weekdayShort(indexFromMonday: Int, locale: Locale): String =
        DayOfWeek.of(indexFromMonday + 1).getDisplayName(TextStyle.SHORT, locale)

    fun weekdayLong(indexFromMonday: Int, locale: Locale): String =
        DayOfWeek.of(indexFromMonday + 1).getDisplayName(TextStyle.FULL, locale)

    fun weekdayShortOfDay(epochDay: Long, locale: Locale): String =
        LocalDate.ofEpochDay(epochDay).dayOfWeek.getDisplayName(TextStyle.SHORT, locale)

    fun dayOfMonth(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).dayOfMonth.toString()
}
