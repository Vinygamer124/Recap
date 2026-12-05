package com.personalrecap.app.service.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class BatterySnapshot(val levelPercent: Int?, val isCharging: Boolean)

@Singleton
class BatterySnapshotReader @Inject constructor(@ApplicationContext private val context: Context) {
    /** Reads the sticky battery state; no permission needed. */
    fun read(): BatterySnapshot {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val plugged = (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else null
        return BatterySnapshot(pct, plugged)
    }
}
