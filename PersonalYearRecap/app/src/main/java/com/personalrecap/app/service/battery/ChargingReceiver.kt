package com.personalrecap.app.service.battery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Plug/unplug broadcasts cannot be declared in the manifest on API 26+, so this is registered
 * dynamically while the process lives. Between process lifetimes the periodic sync catches up.
 */
class ChargingReceiver(
    private val tracker: ChargingTracker,
    private val reader: BatterySnapshotReader,
    private val clock: java.time.Clock,
    private val scope: CoroutineScope,
) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val charging = when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> true
            Intent.ACTION_POWER_DISCONNECTED -> false
            else -> return
        }
        val pending = goAsync()
        scope.launch {
            try {
                tracker.record(clock.millis(), reader.read().levelPercent, charging)
            } finally {
                pending.finish()
            }
        }
    }

    fun register(context: Context) {
        val filter = IntentFilter(Intent.ACTION_POWER_CONNECTED).apply {
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(context, this, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}
