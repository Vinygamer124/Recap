package com.personalrecap.app.app

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Routes that home-screen widgets may open. Anything else is ignored. */
object DeepLinks {
    const val EXTRA_ROUTE = "route"

    private val allowed = setOf(
        Routes.HOME, Routes.STATISTICS, Routes.RECAPS, Routes.WIDGETS, Routes.SETTINGS,
        "story/WEEK", "story/MONTH", "story/YEAR",
    )

    fun isAllowed(route: String?): Boolean = route != null && route in allowed

    /** Distinct data URI per route so each widget gets its own PendingIntent. */
    fun intent(context: Context, route: String): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse("personalrecap://open/$route"), context, MainActivity::class.java).apply {
            putExtra(EXTRA_ROUTE, route)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
}
