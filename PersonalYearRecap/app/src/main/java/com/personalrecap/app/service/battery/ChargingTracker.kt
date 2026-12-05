package com.personalrecap.app.service.battery

import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.dao.BatteryStatsDao
import com.personalrecap.app.core.database.entity.BatteryStatsEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

data class ChargingState(val charging: Boolean?, val sinceMs: Long?)

interface ChargingStateStore {
    suspend fun get(): ChargingState
    suspend fun set(state: ChargingState)
}

/**
 * Records charge events from the moment we first observe the charging state. The first observation
 * is only a baseline (no event, no duration). Plug/unplug are exact while the process is alive and
 * otherwise approximated to the next sync, so durations are best-effort and labelled as such.
 */
@Singleton
class ChargingTracker @Inject constructor(
    private val dao: BatteryStatsDao,
    private val store: ChargingStateStore,
    private val clock: Clock,
) {
    private val mutex = Mutex()

    suspend fun record(nowMs: Long, levelPercent: Int?, charging: Boolean) {
        mutex.withLock {
            val zone = clock.zone
            val today = TimeUtils.epochDayOf(nowMs, zone)
            val state = store.get()

            if (state.charging == null) {
                store.set(ChargingState(charging, null)) // baseline only
            } else if (state.charging != charging) {
                if (charging) {
                    update(today) { it.copy(chargeEventCount = it.chargeEventCount + 1) }
                    store.set(ChargingState(true, nowMs))
                } else {
                    val since = state.sinceMs
                    if (since != null) {
                        for (slice in TimeUtils.splitByDay(since, nowMs, zone)) {
                            update(slice.epochDay) {
                                it.copy(chargingDurationMs = (it.chargingDurationMs ?: 0L) + slice.durationMs)
                            }
                        }
                    }
                    store.set(ChargingState(false, null))
                }
            }

            if (levelPercent != null) {
                update(today) {
                    it.copy(
                        minLevelPercent = minOf(it.minLevelPercent ?: levelPercent, levelPercent),
                        maxLevelPercent = maxOf(it.maxLevelPercent ?: levelPercent, levelPercent),
                    )
                }
            }
        }
    }

    private suspend fun update(day: Long, f: (BatteryStatsEntity) -> BatteryStatsEntity) {
        val row = dao.get(day) ?: BatteryStatsEntity(day, 0, null, null, null)
        dao.upsert(f(row))
    }
}
