package com.personalrecap.app.feature.statistics

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalrecap.app.domain.model.*
import com.personalrecap.app.domain.usecase.*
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

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatisticsViewModel @Inject constructor(
    rankingUseCase: ObserveAppRankingUseCase,
    habitsUseCase: ObserveHabitsUseCase,
    notificationsUseCase: ObserveNotificationRecapUseCase,
    batteryUseCase: ObserveBatteryRecapUseCase,
    overviewUseCase: ObserveOverviewUseCase,
    private val checker: PermissionChecker,
) : ViewModel() {

    private val _period = MutableStateFlow(Period.WEEK)
    val period: StateFlow<Period> = _period.asStateFlow()
    private val _sort = MutableStateFlow(RankSort.DURATION)
    val sort: StateFlow<RankSort> = _sort.asStateFlow()

    // WhileSubscribed: only the visible tab's flow is actually collected.
    private fun <T> share(flow: kotlinx.coroutines.flow.Flow<T>): StateFlow<T?> =
        flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val ranking: StateFlow<AppRanking?> =
        share(combine(_period, _sort) { p, s -> p to s }.flatMapLatest { (p, s) -> rankingUseCase(p, s) })
    val habits: StateFlow<Habits?> = share(_period.flatMapLatest { habitsUseCase(it) })
    val overview: StateFlow<Overview?> = share(_period.flatMapLatest { overviewUseCase(it) })
    val notifications: StateFlow<NotificationRecap?> = share(_period.flatMapLatest { notificationsUseCase(it) })
    val battery: StateFlow<BatteryRecap?> = share(_period.flatMapLatest { batteryUseCase(it) })

    fun setPeriod(p: Period) { _period.value = p }
    fun setSort(s: RankSort) { _sort.value = s }
    fun notificationAccessIntents(): List<Intent> = checker.notificationAccessIntents()
}
