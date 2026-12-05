package com.personalrecap.app.data.collector

import com.personalrecap.app.core.database.entity.ScreenEventEntity
import com.personalrecap.app.core.database.entity.UsageSessionEntity

/** Numeric values of android.app.usage.UsageEvents.Event types we use (stable platform ints). */
object UsageEventTypes {
    const val ACTIVITY_RESUMED = 1        // MOVE_TO_FOREGROUND
    const val ACTIVITY_PAUSED = 2         // MOVE_TO_BACKGROUND
    const val SCREEN_INTERACTIVE = 15     // API 28+
    const val SCREEN_NON_INTERACTIVE = 16 // API 28+
    const val KEYGUARD_SHOWN = 17         // API 28+
    const val KEYGUARD_HIDDEN = 18        // API 28+ (used as the "unlock" estimate)
    const val DEVICE_SHUTDOWN = 26        // API 28+

    val RELEVANT = setOf(
        ACTIVITY_RESUMED, ACTIVITY_PAUSED, SCREEN_INTERACTIVE, SCREEN_NON_INTERACTIVE,
        KEYGUARD_SHOWN, KEYGUARD_HIDDEN, DEVICE_SHUTDOWN,
    )
}

data class RawUsageEvent(val timeMs: Long, val type: Int, val packageName: String?, val className: String?)

data class ParsedUsage(
    /** Only CLOSED sessions. Open ones are re-read next sync, never stored half-finished. */
    val sessions: List<UsageSessionEntity>,
    val screenEvents: List<ScreenEventEntity>,
    /** Earliest start among sessions still open at the end of the window. */
    val openSessionStartMs: Long?,
    /** Oldest event the system returned: marks where real history begins. */
    val firstEventMs: Long?,
    /** Sessions dropped because a missing pause event made them implausibly long. */
    val discardedSessions: Int,
)

object UsageEventParser {
    /** A foreground session longer than this almost certainly lost its "paused" event. */
    const val MAX_SESSION_MS = 12 * 3_600_000L

    private class Open(val startMs: Long) { val classes = HashSet<String>() }

    fun parse(events: List<RawUsageEvent>): ParsedUsage {
        val open = HashMap<String, Open>()
        val sessions = ArrayList<UsageSessionEntity>()
        val screen = ArrayList<ScreenEventEntity>()
        var first: Long? = null
        var discarded = 0

        fun close(pkg: String, o: Open, endMs: Long) {
            if (endMs <= o.startMs) return
            if (endMs - o.startMs > MAX_SESSION_MS) discarded++
            else sessions += UsageSessionEntity(packageName = pkg, startMs = o.startMs, endMs = endMs)
        }

        for (e in events) {
            first = if (first == null) e.timeMs else minOf(first, e.timeMs)
            when (e.type) {
                UsageEventTypes.ACTIVITY_RESUMED -> {
                    val pkg = e.packageName ?: continue
                    open.getOrPut(pkg) { Open(e.timeMs) }.classes += (e.className ?: "")
                }
                UsageEventTypes.ACTIVITY_PAUSED -> {
                    val pkg = e.packageName ?: continue
                    val o = open[pkg] ?: continue // pause without a seen resume: ignore
                    o.classes -= (e.className ?: "")
                    if (o.classes.isEmpty()) {
                        close(pkg, o, e.timeMs)
                        open.remove(pkg)
                    }
                }
                UsageEventTypes.SCREEN_NON_INTERACTIVE, UsageEventTypes.DEVICE_SHUTDOWN -> {
                    open.forEach { (pkg, o) -> close(pkg, o, e.timeMs) }
                    open.clear()
                    if (e.type == UsageEventTypes.SCREEN_NON_INTERACTIVE) screen += ScreenEventEntity(e.timeMs, e.type)
                }
                UsageEventTypes.SCREEN_INTERACTIVE,
                UsageEventTypes.KEYGUARD_SHOWN,
                UsageEventTypes.KEYGUARD_HIDDEN -> screen += ScreenEventEntity(e.timeMs, e.type)
            }
        }
        return ParsedUsage(sessions, screen, open.values.minOfOrNull { it.startMs }, first, discarded)
    }
}
