package com.personalrecap.app.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.personalrecap.app.core.common.ApplicationScope
import com.personalrecap.app.data.collector.SyncScheduler
import com.personalrecap.app.service.battery.BatterySnapshotReader
import com.personalrecap.app.service.battery.ChargingReceiver
import com.personalrecap.app.service.battery.ChargingTracker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import java.time.Clock
import javax.inject.Inject

@HiltAndroidApp
class PersonalRecapApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var scheduler: SyncScheduler
    @Inject lateinit var chargingTracker: ChargingTracker
    @Inject lateinit var batteryReader: BatterySnapshotReader
    @Inject lateinit var clock: Clock
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate() // Hilt injects here
        scheduler.schedulePeriodic()
        ChargingReceiver(chargingTracker, batteryReader, clock, appScope).register(this)
    }
}
