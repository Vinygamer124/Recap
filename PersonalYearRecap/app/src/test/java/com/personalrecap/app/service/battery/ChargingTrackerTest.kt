package com.personalrecap.app.service.battery

import com.personalrecap.app.core.database.dao.BatteryStatsDao
import com.personalrecap.app.core.database.entity.BatteryStatsEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class ChargingTrackerTest {
    private class FakeDao : BatteryStatsDao {
        val rows = HashMap<Long, BatteryStatsEntity>()
        override suspend fun upsert(item: BatteryStatsEntity) { rows[item.epochDay] = item }
        override suspend fun get(epochDay: Long) = rows[epochDay]
        override fun observeRange(fromDay: Long, toDay: Long): Flow<List<BatteryStatsEntity>> = flowOf(rows.values.toList())
    }

    private class FakeStore : ChargingStateStore {
        var state = ChargingState(null, null)
        override suspend fun get() = state
        override suspend fun set(state: ChargingState) { this.state = state }
    }

    private val hour = 3_600_000L
    private val clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)

    @Test fun firstObservationIsOnlyABaseline() = runTest {
        val dao = FakeDao()
        val t = ChargingTracker(dao, FakeStore(), clock)
        t.record(10 * hour, 50, charging = true)
        assertEquals(0, dao.rows.getValue(0).chargeEventCount)
        assertNull(dao.rows.getValue(0).chargingDurationMs)
    }

    @Test fun plugAndUnplugRecordsEventAndDuration() = runTest {
        val dao = FakeDao()
        val t = ChargingTracker(dao, FakeStore(), clock)
        t.record(1 * hour, 40, charging = false) // baseline
        t.record(2 * hour, 41, charging = true)
        t.record(5 * hour, 90, charging = false)
        val row = dao.rows.getValue(0)
        assertEquals(1, row.chargeEventCount)
        assertEquals(3 * hour, row.chargingDurationMs)
        assertEquals(40, row.minLevelPercent)
        assertEquals(90, row.maxLevelPercent)
    }

    @Test fun chargeAcrossMidnightIsSplitByDay() = runTest {
        val dao = FakeDao()
        val t = ChargingTracker(dao, FakeStore(), clock)
        t.record(0, null, charging = false)
        t.record(22 * hour, null, charging = true)
        t.record(26 * hour, null, charging = false)
        assertEquals(2 * hour, dao.rows.getValue(0).chargingDurationMs)
        assertEquals(2 * hour, dao.rows.getValue(1).chargingDurationMs)
    }

    @Test fun repeatedSameStateAddsNoEvents() = runTest {
        val dao = FakeDao()
        val t = ChargingTracker(dao, FakeStore(), clock)
        t.record(1 * hour, 10, charging = false)
        t.record(2 * hour, 9, charging = false)
        t.record(3 * hour, 8, charging = false)
        assertEquals(0, dao.rows.getValue(0).chargeEventCount)
        assertEquals(8, dao.rows.getValue(0).minLevelPercent)
    }
}
