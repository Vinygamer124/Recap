package com.personalrecap.app.data.collector

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.coroutines.cancellation.CancellationException

@HiltWorker
class UsageSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val coordinator: SyncCoordinator,
    private val widgets: com.personalrecap.app.feature.widgets.glance.WidgetUpdater,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        coordinator.sync()
        widgets.updateAll() // keep home-screen widgets in step with the freshly aggregated data
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        if (runAttemptCount < 3) Result.retry() else Result.failure()
    }
}
