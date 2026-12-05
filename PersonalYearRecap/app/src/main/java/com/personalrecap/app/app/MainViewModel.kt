package com.personalrecap.app.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalrecap.app.core.datastore.UserPreferences
import com.personalrecap.app.core.datastore.UserPreferencesRepository
import com.personalrecap.app.data.collector.SyncScheduler
import com.personalrecap.app.data.repository.CollectionMetadataRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    prefs: UserPreferencesRepository,
    metadata: CollectionMetadataRepository,
    scheduler: SyncScheduler,
) : ViewModel() {

    /** Null until DataStore has been read, so we never flash onboarding for a returning user. */
    val preferences: StateFlow<UserPreferences?> = prefs.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { metadata.ensureInstallRecorded() }
        scheduler.syncNow()
    }
}
