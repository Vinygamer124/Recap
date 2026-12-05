package com.personalrecap.app.feature.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalrecap.app.core.database.entity.CollectionMetadataEntity
import com.personalrecap.app.core.datastore.UserPreferences
import com.personalrecap.app.core.datastore.UserPreferencesRepository
import com.personalrecap.app.core.model.AppLanguage
import com.personalrecap.app.core.model.CollectionSource
import com.personalrecap.app.core.model.ThemeMode
import com.personalrecap.app.data.collector.SyncScheduler
import com.personalrecap.app.data.repository.CollectionMetadataRepository
import com.personalrecap.app.data.repository.DataManagementRepository
import com.personalrecap.app.service.usage.PermissionChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val sources: Map<CollectionSource, CollectionMetadataEntity> = emptyMap(),
)

data class PermissionState(val usageAccess: Boolean = false, val notificationAccess: Boolean = false)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: UserPreferencesRepository,
    metadata: CollectionMetadataRepository,
    private val data: DataManagementRepository,
    private val checker: PermissionChecker,
    private val scheduler: SyncScheduler,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> =
        combine(prefs.preferences, metadata.status) { p, s -> SettingsUiState(p, s) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private val _permissions = MutableStateFlow(PermissionState())
    val permissions: StateFlow<PermissionState> = _permissions.asStateFlow()

    private val _dataCleared = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val dataCleared: SharedFlow<Unit> = _dataCleared.asSharedFlow()

    /** Call on every resume: the user may have just come back from system settings. */
    fun refreshPermissions() {
        _permissions.value = PermissionState(
            usageAccess = checker.isUsageAccessGranted(),
            notificationAccess = checker.isNotificationAccessEnabled(),
        )
        scheduler.syncNow() // also records "permission denied/available" in the status list
    }

    fun usageAccessIntents(): List<Intent> = checker.usageAccessIntents()
    fun notificationAccessIntents(): List<Intent> = checker.notificationAccessIntents()

    fun setLanguage(language: AppLanguage) = viewModelScope.launch { prefs.setLanguage(language) }
    fun setTheme(mode: ThemeMode) = viewModelScope.launch { prefs.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { prefs.setDynamicColor(enabled) }

    fun clearAllData() = viewModelScope.launch {
        data.clearAllData()
        _dataCleared.tryEmit(Unit)
    }
}
