package com.personalrecap.app.data.collector

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PackageCategoryResolver @Inject constructor(@ApplicationContext private val context: Context) {
    private val cache = ConcurrentHashMap<String, Int>()
    private val unknown = -2

    /** ApplicationInfo.category, or null when undefined / the app is no longer installed. */
    @Suppress("DEPRECATION")
    fun categoryOf(packageName: String): Int? {
        val v = cache.getOrPut(packageName) {
            try {
                val c = context.packageManager.getApplicationInfo(packageName, 0).category
                if (c == ApplicationInfo.CATEGORY_UNDEFINED) unknown else c
            } catch (_: PackageManager.NameNotFoundException) {
                unknown
            }
        }
        return if (v == unknown) null else v
    }
}
