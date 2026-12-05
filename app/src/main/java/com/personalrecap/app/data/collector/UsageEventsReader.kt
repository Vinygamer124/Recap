package com.personalrecap.app.data.collector

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UsageEventsReader @Inject constructor(@ApplicationContext private val context: Context) {

    /** Blocking; call off the main thread. Throws SecurityException if Usage Access was revoked. */
    fun read(fromMs: Long, toMs: Long): List<RawUsageEvent> {
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyList()
        val events = usm.queryEvents(fromMs, toMs) ?: return emptyList()
        val e = UsageEvents.Event()
        val out = ArrayList<RawUsageEvent>()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType in UsageEventTypes.RELEVANT) {
                out += RawUsageEvent(e.timeStamp, e.eventType, e.packageName, e.className)
            }
        }
        return out
    }
}
