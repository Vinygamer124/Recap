package com.personalrecap.app.feature.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalrecap.app.R
import com.personalrecap.app.core.common.LanguageManager
import com.personalrecap.app.core.database.entity.CollectionMetadataEntity
import com.personalrecap.app.core.model.AppLanguage
import com.personalrecap.app.core.model.CollectionSource
import com.personalrecap.app.core.model.DataAvailability
import com.personalrecap.app.core.model.ThemeMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmClear by remember { mutableStateOf(false) }
    val clearedMessage = stringResource(R.string.settings_data_cleared)
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    var rationale by remember { mutableStateOf<PermissionKind?>(null) }
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPermissions() }

    LaunchedEffect(viewModel) {
        viewModel.dataCleared.collect { snackbar.showSnackbar(clearedMessage) }
    }

    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    }
    val zone = remember { ZoneId.systemDefault() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.settings_title)) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = inner.calculateTopPadding() + 8.dp,
                bottom = inner.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            section {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
                val selected = state.preferences.language ?: LanguageManager.current()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selected == AppLanguage.ENGLISH,
                        onClick = { viewModel.setLanguage(AppLanguage.ENGLISH) },
                        label = { Text(stringResource(R.string.language_english)) },
                    )
                    FilterChip(
                        selected = selected == AppLanguage.VIETNAMESE,
                        onClick = { viewModel.setLanguage(AppLanguage.VIETNAMESE) },
                        label = { Text(stringResource(R.string.language_vietnamese)) },
                    )
                }
            }

            section {
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeChip(ThemeMode.SYSTEM, R.string.theme_system, state.preferences.themeMode, viewModel::setTheme)
                    ThemeChip(ThemeMode.LIGHT, R.string.theme_light, state.preferences.themeMode, viewModel::setTheme)
                    ThemeChip(ThemeMode.DARK, R.string.theme_dark, state.preferences.themeMode, viewModel::setTheme)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_dynamic_color), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.settings_dynamic_color_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.preferences.dynamicColor,
                            onCheckedChange = viewModel::setDynamicColor,
                        )
                    }
                }
            }

            section {
                Text(stringResource(R.string.settings_privacy_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.settings_privacy_body), style = MaterialTheme.typography.bodyMedium)
            }

            section {
                Text(stringResource(R.string.settings_data_status_title), style = MaterialTheme.typography.titleMedium)
                state.preferences.installedAtMs?.let { ms ->
                    val date = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
                    Text(
                        stringResource(R.string.settings_installed_on, dateFormat.format(date)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CollectionSource.entries.forEach { source ->
                    state.sources[source]?.let { SourceStatusRow(source, it, dateFormat, zone) }
                }
            }

            section {
                Text(stringResource(R.string.permissions_title), style = MaterialTheme.typography.titleMedium)
                PermissionRow(
                    title = R.string.permission_usage_title,
                    why = R.string.permission_usage_why,
                    granted = permissions.usageAccess,
                    onGrant = { rationale = PermissionKind.USAGE },
                )
                PermissionRow(
                    title = R.string.permission_notifications_title,
                    why = R.string.permission_notifications_why,
                    granted = permissions.notificationAccess,
                    onGrant = { rationale = PermissionKind.NOTIFICATIONS },
                )
                Text(
                    stringResource(R.string.permission_battery_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            section {
                Text(stringResource(R.string.settings_clear_data), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_clear_data_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { confirmClear = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text(stringResource(R.string.settings_clear_data)) }
            }
        }
    }

    rationale?.let { kind ->
        val (title, why) = when (kind) {
            PermissionKind.USAGE -> R.string.permission_usage_title to R.string.permission_usage_why
            PermissionKind.NOTIFICATIONS -> R.string.permission_notifications_title to R.string.permission_notifications_why
        }
        AlertDialog(
            onDismissRequest = { rationale = null },
            title = { Text(stringResource(title)) },
            text = { Text(stringResource(why)) },
            confirmButton = {
                TextButton(onClick = {
                    rationale = null
                    val intents = when (kind) {
                        PermissionKind.USAGE -> viewModel.usageAccessIntents()
                        PermissionKind.NOTIFICATIONS -> viewModel.notificationAccessIntents()
                    }
                    launchFirstAvailable(context, intents)
                }) { Text(stringResource(R.string.permission_open_settings)) }
            },
            dismissButton = {
                TextButton(onClick = { rationale = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.settings_clear_data_confirm_title)) },
            text = { Text(stringResource(R.string.settings_clear_data_confirm_body)) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; viewModel.clearAllData() }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

private fun LazyListScope.section(content: @Composable () -> Unit) {
    item {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
        }
    }
}

@Composable
private fun ThemeChip(mode: ThemeMode, label: Int, current: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    FilterChip(selected = current == mode, onClick = { onSelect(mode) }, label = { Text(stringResource(label)) })
}

@Composable
internal fun SourceStatusRow(
    source: CollectionSource,
    meta: CollectionMetadataEntity,
    dateFormat: DateTimeFormatter,
    zone: ZoneId,
) {
    val name = when (source) {
        CollectionSource.USAGE_STATS -> R.string.source_usage_stats
        CollectionSource.NOTIFICATIONS -> R.string.source_notifications
        CollectionSource.BATTERY -> R.string.source_battery
        CollectionSource.SCREEN_EVENTS -> R.string.source_screen_events
    }
    // Unavailable is shown as a state, never as a zero value.
    val status: String = when (meta.availability) {
        DataAvailability.PERMISSION_DENIED -> stringResource(R.string.status_permission_denied)
        DataAvailability.UNSUPPORTED -> stringResource(R.string.status_unsupported)
        DataAvailability.UNKNOWN -> stringResource(R.string.status_not_started)
        DataAvailability.AVAILABLE -> {
            val since = meta.firstDataEpochDay?.let { dateFormat.format(LocalDate.ofEpochDay(it)) }
                ?: meta.enabledAtMs?.let { dateFormat.format(Instant.ofEpochMilli(it).atZone(zone).toLocalDate()) }
            if (since != null) stringResource(R.string.status_collecting_since, since)
            else stringResource(R.string.status_not_started)
        }
    }
    Column {
        Text(stringResource(name), style = MaterialTheme.typography.titleSmall)
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal enum class PermissionKind { USAGE, NOTIFICATIONS }

internal fun launchFirstAvailable(context: Context, intents: List<Intent>) {
    for (intent in intents) {
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // try the next, less specific intent
        }
    }
}

@Composable
internal fun PermissionRow(title: Int, why: Int, granted: Boolean, onGrant: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(if (granted) R.string.permission_granted else R.string.permission_not_granted),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!granted) {
            TextButton(onClick = onGrant) { Text(stringResource(R.string.permission_grant)) }
        }
    }
}
