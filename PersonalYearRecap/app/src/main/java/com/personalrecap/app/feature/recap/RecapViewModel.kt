package com.personalrecap.app.feature.recap

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalrecap.app.domain.model.Period
import com.personalrecap.app.domain.model.RecapData
import com.personalrecap.app.domain.usecase.ObserveRecapUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class RecapViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeRecap: ObserveRecapUseCase,
) : ViewModel() {
    val period: Period = savedStateHandle.get<String>("period")
        ?.let { runCatching { Period.valueOf(it) }.getOrNull() } ?: Period.WEEK

    val recap: StateFlow<RecapData?> =
        observeRecap(period).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
