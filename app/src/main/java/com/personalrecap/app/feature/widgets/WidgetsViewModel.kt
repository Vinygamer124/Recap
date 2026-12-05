package com.personalrecap.app.feature.widgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalrecap.app.core.model.ThemeMode
import com.personalrecap.app.domain.model.Period
import com.personalrecap.app.feature.widgets.glance.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WidgetsViewModel @Inject constructor(
    private val prefsRepo: WidgetPreferencesRepository,
    private val repo: WidgetRepository,
    private val updater: WidgetUpdater,
) : ViewModel() {

    val prefs: StateFlow<WidgetPrefs> =
        prefsRepo.prefs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WidgetPrefs())

    private val refresh = MutableStateFlow(0)

    /** Real data for each widget kind (null while loading), so previews never show invented numbers. */
    val previews: StateFlow<Map<WidgetKind, WidgetSnapshot>?> =
        combine(prefsRepo.prefs.map { it.period }.distinctUntilChanged(), refresh) { p, _ -> p }
            .mapLatest { period ->
                WidgetKind.entries.associateWith { repo.snapshot(it.fixedPeriod ?: period, it.topApps) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun refreshPreviews() { refresh.value++ }

    fun setStyle(v: WidgetStyle) = viewModelScope.launch { prefsRepo.setStyle(v); updater.updateAll() }
    fun setMode(v: ThemeMode) = viewModelScope.launch { prefsRepo.setMode(v); updater.updateAll() }
    fun setPeriod(v: Period) = viewModelScope.launch { prefsRepo.setPeriod(v); updater.updateAll() }
}
