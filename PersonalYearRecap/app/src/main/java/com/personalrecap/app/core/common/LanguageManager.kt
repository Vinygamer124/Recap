package com.personalrecap.app.core.common

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.personalrecap.app.core.model.AppLanguage
import java.util.Locale

object LanguageManager {

    /** Applies the language app-wide; AppCompat persists it and recreates activities. */
    fun apply(language: AppLanguage) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
    }

    /** Language explicitly chosen via AppCompat, or the closest supported system language. */
    fun current(): AppLanguage {
        val applied = AppCompatDelegate.getApplicationLocales()
        val tag = if (!applied.isEmpty) applied[0]?.language else Locale.getDefault().language
        return AppLanguage.fromTag(tag) ?: AppLanguage.ENGLISH
    }
}
