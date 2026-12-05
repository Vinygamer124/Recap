package com.personalrecap.app.service.notification

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.personalrecap.app.core.common.ApplicationScope
import com.personalrecap.app.core.model.CollectionSource
import com.personalrecap.app.core.model.DataAvailability
import com.personalrecap.app.data.repository.CollectionMetadataRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

@AndroidEntryPoint
class RecapNotificationListener : NotificationListenerService() {

    @Inject lateinit var recorder: NotificationRecorder
    @Inject lateinit var metadata: CollectionMetadataRepository
    @Inject lateinit var clock: Clock
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onListenerConnected() {
        scope.launch {
            metadata.markAvailability(CollectionSource.NOTIFICATIONS, DataAvailability.AVAILABLE, clock.millis())
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return // persistent media/navigation/foreground-service entries
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return // avoid double count
        // Only identifiers are read here; title/text/extras are deliberately never touched.
        scope.launch { recorder.record(sbn.key, sbn.packageName, sbn.postTime) }
    }
}
