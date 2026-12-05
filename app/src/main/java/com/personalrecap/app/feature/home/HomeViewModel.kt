package com.personalrecap.app.feature.home

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalrecap.app.data.collector.SyncScheduler
import com.personalrecap.app.domain.model.Overview
import com.personalrecap.app.domain.model.Period
import com.personalrecap.app.domain.usecase.ObserveOverviewUseCase
import com.personalrecap.app.service.usage.PermissionChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeOverview: ObserveOverviewUseCase,
    private val scheduler: SyncScheduler,
    private val checker: PermissionChecker,
) : ViewModel() {

    private val _period = MutableStateFlow(Period.WEEK)
    val period: StateFlow<Period> = _period.asStateFlow()

    /** Bumped on resume so "today" (and therefore the ranges) is re-evaluated after midnight. */
    private val refresh = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val overview: StateFlow<Overview?> = combine(_period, refresh) { p, _ -> p }
        .flatMapLatest { observeOverview(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setPeriod(p: Period) { _period.value = p }

    fun onResume() {
        refresh.value++
        scheduler.syncNow()
    }

    fun usageAccessIntents(): List<Intent> = checker.usageAccessIntents()
}
