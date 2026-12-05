package com.personalrecap.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.personalrecap.app.core.common.LanguageManager
import com.personalrecap.app.core.model.AppLanguage
import com.personalrecap.app.core.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

data class UserPreferences(
    /** Null until the user picks one; the UI then follows the system language (en/vi). */
    val language: AppLanguage? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val onboardingDone: Boolean = false,
    /** Package firstInstallTime recorded on first run; null before first run. */
    val installedAtMs: Long? = null,
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val INSTALLED_AT = longPreferencesKey("installed_at_ms")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { p ->
        UserPreferences(
            language = AppLanguage.fromTag(p[Keys.LANGUAGE]),
            themeMode = p[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            dynamicColor = p[Keys.DYNAMIC] ?: true,
            onboardingDone = p[Keys.ONBOARDING] ?: false,
            installedAtMs = p[Keys.INSTALLED_AT],
        )
    }

    /** Persists the choice (for widgets / next launch) and applies it app-wide. */
    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.tag }
        LanguageManager.apply(language)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC] = enabled }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING] = done }
    }

    /** Records the installation date once; later calls keep the original value. */
    suspend fun recordInstallIfAbsent(installedAtMs: Long) {
        context.dataStore.edit { if (it[Keys.INSTALLED_AT] == null) it[Keys.INSTALLED_AT] = installedAtMs }
    }

    suspend fun current(): UserPreferences = preferences.first()
}
