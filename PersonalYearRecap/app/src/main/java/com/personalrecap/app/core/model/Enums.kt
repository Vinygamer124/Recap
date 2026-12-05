package com.personalrecap.app.core.model

/** Independent data sources, each with its own permission and coverage window. */
enum class CollectionSource { USAGE_STATS, NOTIFICATIONS, BATTERY, SCREEN_EVENTS }

/**
 * Whether a source can currently deliver data. UNKNOWN / PERMISSION_DENIED / UNSUPPORTED
 * must never be rendered as "0": the UI shows them as unavailable.
 */
enum class DataAvailability { UNKNOWN, AVAILABLE, PERMISSION_DENIED, UNSUPPORTED }

enum class MilestoneType {
    FIRST_TRACKED_DAY,
    LONGEST_USAGE_DAY,
    MOST_ACTIVE_MONTH,
    MOST_USED_APP,
    LONGEST_STREAK,
}

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    VIETNAMESE("vi");

    companion object {
        fun fromTag(tag: String?): AppLanguage? = entries.firstOrNull { it.tag == tag }
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }
