package com.personalrecap.app.data.collector

import com.personalrecap.app.data.collector.UsageEventTypes.ACTIVITY_PAUSED
import com.personalrecap.app.data.collector.UsageEventTypes.ACTIVITY_RESUMED
import com.personalrecap.app.data.collector.UsageEventTypes.DEVICE_SHUTDOWN
import com.personalrecap.app.data.collector.UsageEventTypes.KEYGUARD_HIDDEN
import com.personalrecap.app.data.collector.UsageEventTypes.SCREEN_NON_INTERACTIVE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageEventParserTest {
    private fun ev(t: Long, type: Int, pkg: String? = "a", cls: String? = "A1") = RawUsageEvent(t, type, pkg, cls)

    @Test fun simpleSessionIsClosed() {
        val r = UsageEventParser.parse(listOf(ev(1_000, ACTIVITY_RESUMED), ev(5_000, ACTIVITY_PAUSED)))
        assertEquals(1, r.sessions.size)
        assertEquals(1_000L, r.sessions[0].startMs)
        assertEquals(5_000L, r.sessions[0].endMs)
        assertNull(r.openSessionStartMs)
    }

    @Test fun switchingActivitiesInsideOneAppIsOneSession() {
        val r = UsageEventParser.parse(
            listOf(
                ev(1_000, ACTIVITY_RESUMED, cls = "A1"),
                ev(2_000, ACTIVITY_RESUMED, cls = "A2"),
                ev(2_000, ACTIVITY_PAUSED, cls = "A1"),
                ev(4_000, ACTIVITY_PAUSED, cls = "A2"),
            )
        )
        assertEquals(1, r.sessions.size)
        assertEquals(1_000L, r.sessions[0].startMs)
        assertEquals(4_000L, r.sessions[0].endMs)
    }

    @Test fun screenOffClosesOpenSessionsAndIsLogged() {
        val r = UsageEventParser.parse(listOf(ev(1_000, ACTIVITY_RESUMED), ev(3_000, SCREEN_NON_INTERACTIVE, null, null)))
        assertEquals(3_000L, r.sessions.single().endMs)
        assertEquals(1, r.screenEvents.size)
    }

    @Test fun deviceShutdownClosesSessions() {
        val r = UsageEventParser.parse(listOf(ev(1_000, ACTIVITY_RESUMED), ev(2_000, DEVICE_SHUTDOWN, null, null)))
        assertEquals(1, r.sessions.size)
    }

    @Test fun openSessionIsNotEmittedButItsStartIsReported() {
        val r = UsageEventParser.parse(listOf(ev(1_000, ACTIVITY_RESUMED)))
        assertTrue(r.sessions.isEmpty())
        assertEquals(1_000L, r.openSessionStartMs)
    }

    @Test fun implausiblyLongSessionIsDiscardedAndCounted() {
        val r = UsageEventParser.parse(listOf(ev(0, ACTIVITY_RESUMED), ev(13 * 3_600_000L, ACTIVITY_PAUSED)))
        assertTrue(r.sessions.isEmpty())
        assertEquals(1, r.discardedSessions)
    }

    @Test fun pauseWithoutSeenResumeIsIgnored() {
        val r = UsageEventParser.parse(listOf(ev(1_000, ACTIVITY_PAUSED)))
        assertTrue(r.sessions.isEmpty())
        assertNull(r.openSessionStartMs)
    }

    @Test fun firstEventIsTheEarliestTimestamp() {
        val r = UsageEventParser.parse(listOf(ev(5_000, KEYGUARD_HIDDEN, null, null), ev(2_000, KEYGUARD_HIDDEN, null, null)))
        assertEquals(2_000L, r.firstEventMs)
    }
}
