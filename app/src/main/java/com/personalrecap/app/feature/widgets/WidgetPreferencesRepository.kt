package com.personalrecap.app.feature.widgets

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.personalrecap.app.core.model.ThemeMode
import com.personalrecap.app.domain.model.Period
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.widgetStore: DataStore<Preferences> by preferencesDataStore(name = "widget_prefs")

@Singleton
class WidgetPreferencesRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val style = stringPreferencesKey("style")
    private val mode = stringPreferencesKey("mode")
    private val period = stringPreferencesKey("period")

    val prefs: Flow<WidgetPrefs> = context.widgetStore.data.map { p ->
        WidgetPrefs(
            style = p[style]?.let { runCatching { WidgetStyle.valueOf(it) }.getOrNull() } ?: WidgetStyle.DYNAMIC,
            mode = p[mode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            period = p[period]?.let { runCatching { Period.valueOf(it) }.getOrNull() } ?: Period.WEEK,
        )
    }

    suspend fun current(): WidgetPrefs = prefs.first()
    suspend fun setStyle(v: WidgetStyle) { context.widgetStore.edit { it[style] = v.name } }
    suspend fun setMode(v: ThemeMode) { context.widgetStore.edit { it[mode] = v.name } }
    suspend fun setPeriod(v: Period) { context.widgetStore.edit { it[period] = v.name } }
}
