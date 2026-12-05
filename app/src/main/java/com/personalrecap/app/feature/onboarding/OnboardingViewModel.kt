package com.personalrecap.app.feature.onboarding

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalrecap.app.core.database.entity.CollectionMetadataEntity
import com.personalrecap.app.core.datastore.UserPreferencesRepository
import com.personalrecap.app.core.model.CollectionSource
import com.personalrecap.app.data.collector.SyncScheduler
import com.personalrecap.app.data.repository.CollectionMetadataRepository
import com.personalrecap.app.feature.settings.PermissionState
import com.personalrecap.app.service.usage.PermissionChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val prefs: UserPreferencesRepository,
    private val checker: PermissionChecker,
    private val scheduler: SyncScheduler,
    metadata: CollectionMetadataRepository,
) : ViewModel() {

    private val _permissions = MutableStateFlow(PermissionState())
    val permissions: StateFlow<PermissionState> = _permissions.asStateFlow()

    val sources: StateFlow<Map<CollectionSource, CollectionMetadataEntity>> =
        metadata.status.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun refreshPermissions() {
        _permissions.value = PermissionState(checker.isUsageAccessGranted(), checker.isNotificationAccessEnabled())
        scheduler.syncNow() // updates the status list shown on the last page
    }

    fun usageAccessIntents(): List<Intent> = checker.usageAccessIntents()
    fun notificationAccessIntents(): List<Intent> = checker.notificationAccessIntents()

    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            prefs.setOnboardingDone(true)
            scheduler.syncNow()
            onDone()
        }
    }
}
