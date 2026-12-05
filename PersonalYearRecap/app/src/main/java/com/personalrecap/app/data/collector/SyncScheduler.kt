package com.personalrecap.app.data.collector

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Unique work names + KEEP policies = no duplicate background jobs. */
@Singleton
class SyncScheduler @Inject constructor(@ApplicationContext private val context: Context) {

    private val workManager get() = WorkManager.getInstance(context)

    /** Every ~3 hours (flexible), skipped while the battery is low. Android may delay it further. */
    fun schedulePeriodic() {
        val request = PeriodicWorkRequestBuilder<UsageSyncWorker>(3, TimeUnit.HOURS, 30, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        workManager.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** On app open / after a permission change. Ignored while a previous one is queued or running. */
    fun syncNow() {
        workManager.enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<UsageSyncWorker>().build())
    }

    private companion object {
        const val PERIODIC = "usage_sync_periodic"
        const val NOW = "usage_sync_now"
    }
}
