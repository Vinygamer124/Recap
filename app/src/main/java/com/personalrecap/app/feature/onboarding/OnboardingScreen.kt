package com.personalrecap.app.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalrecap.app.R
import com.personalrecap.app.core.model.CollectionSource
import com.personalrecap.app.feature.settings.SourceStatusRow
import com.personalrecap.app.feature.settings.launchFirstAvailable
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val PAGES = 5

@Composable
fun OnboardingScreen(onFinished: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val pager = rememberPagerState(pageCount = { PAGES })
    val scope = rememberCoroutineScope()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val zone = remember { ZoneId.systemDefault() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPermissions() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding()) {
        HorizontalPager(pager, Modifier.weight(1f), userScrollEnabled = false) { page ->
            Column(
                Modifier.fillMaxSize().padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                when (page) {
                    0 -> {
                        Text(stringResource(R.string.onb_welcome_title), style = MaterialTheme.typography.displaySmall)
                        Text(stringResource(R.string.onb_welcome_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    1 -> {
                        Text(stringResource(R.string.onb_privacy_title), style = MaterialTheme.typography.headlineLarge)
                        listOf(R.string.onb_privacy_1, R.string.onb_privacy_2, R.string.onb_privacy_3).forEach {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(stringResource(it), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    2 -> PermissionPage(
                        title = R.string.onb_usage_title,
                        why = R.string.permission_usage_why,
                        granted = permissions.usageAccess,
                        onOpen = { launchFirstAvailable(context, viewModel.usageAccessIntents()) },
                    )
                    3 -> PermissionPage(
                        title = R.string.onb_notif_title,
                        why = R.string.permission_notifications_why,
                        granted = permissions.notificationAccess,
                        onOpen = { launchFirstAvailable(context, viewModel.notificationAccessIntents()) },
                    )
                    else -> {
                        Text(stringResource(R.string.onb_status_title), style = MaterialTheme.typography.headlineLarge)
                        Text(stringResource(R.string.onb_status_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        CollectionSource.entries.forEach { s -> sources[s]?.let { SourceStatusRow(s, it, dateFormat, zone) } }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (pager.currentPage > 0) {
                TextButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }) { Text(stringResource(R.string.onb_back)) }
            } else Box(Modifier.size(1.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(PAGES) { i ->
                    Box(
                        Modifier.size(8.dp).clip(CircleShape).background(
                            if (i == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }
            }

            val last = pager.currentPage == PAGES - 1
            val grantedHere = (pager.currentPage == 2 && permissions.usageAccess) || (pager.currentPage == 3 && permissions.notificationAccess)
            val skipLabel = pager.currentPage in 2..3 && !grantedHere
            if (last) {
                Button(onClick = { viewModel.finish(onFinished) }) { Text(stringResource(R.string.onb_start)) }
            } else if (skipLabel) {
                OutlinedButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) { Text(stringResource(R.string.onb_skip)) }
            } else {
                Button(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) { Text(stringResource(R.string.onb_next)) }
            }
        }
    }
}

@Composable
private fun PermissionPage(title: Int, why: Int, granted: Boolean, onOpen: () -> Unit) {
    Text(stringResource(title), style = MaterialTheme.typography.headlineLarge)
    Text(stringResource(why), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (granted) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.permission_granted), style = MaterialTheme.typography.titleMedium)
        }
    } else {
        Button(onClick = onOpen) { Text(stringResource(R.string.permission_open_settings)) }
    }
}
