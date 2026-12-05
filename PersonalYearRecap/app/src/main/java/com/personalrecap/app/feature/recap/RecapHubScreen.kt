package com.personalrecap.app.feature.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.personalrecap.app.R
import com.personalrecap.app.core.common.durationText
import com.personalrecap.app.core.designsystem.RecapGradients
import com.personalrecap.app.domain.model.DataState
import com.personalrecap.app.domain.model.Overview
import com.personalrecap.app.domain.model.Period
import com.personalrecap.app.domain.usecase.ObserveOverviewUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class RecapHubViewModel @Inject constructor(observeOverview: ObserveOverviewUseCase) : ViewModel() {
    val overviews: Map<Period, StateFlow<Overview?>> = Period.entries.associateWith { p ->
        observeOverview(p).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }
}

@Composable
fun RecapHubScreen(onOpenStory: (Period) -> Unit, viewModel: RecapHubViewModel = hiltViewModel()) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                stringResource(R.string.recap_hub_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.statusBarsPadding().padding(top = 12.dp),
            )
        }
        Period.entries.forEachIndexed { i, period ->
            item(key = period.name) {
                val overview by viewModel.overviews.getValue(period).collectAsStateWithLifecycle()
                val ready = overview?.state == DataState.READY
                Box(
                    Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(28.dp))
                        .background(RecapGradients.forIndex(i))
                        .clickable(enabled = ready) { onOpenStory(period) }
                        .padding(20.dp),
                    contentAlignment = androidx.compose.ui.Alignment.BottomStart,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(
                                when (period) {
                                    Period.WEEK -> R.string.recap_week_title
                                    Period.MONTH -> R.string.recap_month_title
                                    Period.YEAR -> R.string.recap_year_title
                                }
                            ),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                        )
                        Text(
                            if (ready) stringResource(R.string.recap_hub_total, durationText(overview!!.totalMs))
                            else stringResource(R.string.recap_no_data),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                        if (ready) Text(stringResource(R.string.recap_play), style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
        }
    }
}
