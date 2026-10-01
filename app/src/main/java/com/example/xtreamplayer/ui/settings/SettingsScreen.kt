@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.xtreamplayer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.local.AppLanguage
import com.example.xtreamplayer.data.local.AppTheme
import com.example.xtreamplayer.data.local.LiveStreamFormat
import com.example.xtreamplayer.data.local.RefreshPolicy
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.rememberSettingsRepository

@Composable
fun SettingsScreen(
    repository: XtreamRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val appContext = remember { context.applicationContext }
    val settingsRepository = rememberSettingsRepository()
    val viewModel: SettingsViewModel = viewModel(
        factory = ViewModelFactory { SettingsViewModel(settingsRepository, repository, appContext) }
    )
    val settings by viewModel.settings.collectAsState()
    val refreshState by viewModel.refreshState.collectAsState()

    var showClearFavoritesConfirm by remember { mutableStateOf(false) }
    var showPinSetup by remember { mutableStateOf(false) }
    var cacheClearedMessage by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            SectionTitle(stringResource(R.string.settings_section_appearance))
            Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyMedium)
            ThemeOption(AppTheme.CINE_OSCURO, stringResource(R.string.theme_cine_oscuro), settings.theme, viewModel::setTheme)
            ThemeOption(AppTheme.ARTICO, stringResource(R.string.theme_artico), settings.theme, viewModel::setTheme)
            ThemeOption(AppTheme.ESMERALDA, stringResource(R.string.theme_esmeralda), settings.theme, viewModel::setTheme)

            Spacer()
            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.bodyMedium)
            LanguageOption(AppLanguage.SPANISH, "Español", settings.language, viewModel::setLanguage)
            LanguageOption(AppLanguage.ENGLISH, "English", settings.language, viewModel::setLanguage)

            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            SectionTitle(stringResource(R.string.settings_section_playback))
            SettingSwitchRow(
                label = stringResource(R.string.settings_subtitles_default),
                checked = settings.subtitlesDefaultOn,
                onCheckedChange = viewModel::setSubtitlesDefaultOn
            )
            SettingSwitchRow(
                label = stringResource(R.string.settings_pip),
                checked = settings.pipEnabled,
                onCheckedChange = viewModel::setPipEnabled
            )
            Text(stringResource(R.string.settings_live_format), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            LiveFormatOption(LiveStreamFormat.AUTO, stringResource(R.string.live_format_auto), settings.liveStreamFormat, viewModel::setLiveStreamFormat)
            LiveFormatOption(LiveStreamFormat.HLS, "HLS (.m3u8)", settings.liveStreamFormat, viewModel::setLiveStreamFormat)
            LiveFormatOption(LiveStreamFormat.TS, "MPEG-TS (.ts)", settings.liveStreamFormat, viewModel::setLiveStreamFormat)

            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            SectionTitle(stringResource(R.string.settings_section_guide))
            SettingSwitchRow(
                label = stringResource(R.string.settings_show_epg_in_list),
                checked = settings.showEpgInChannelList,
                onCheckedChange = viewModel::setShowEpgInChannelList
            )
            Text(stringResource(R.string.settings_recent_limit), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                listOf(10, 15, 30, 50).forEach { limit ->
                    val selected = settings.recentlyAddedLimit == limit
                    OutlinedButton(onClick = { viewModel.setRecentlyAddedLimit(limit) }) {
                        Text(if (selected) "• $limit" else "$limit")
                    }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            SectionTitle(stringResource(R.string.settings_section_data))
            OutlinedButton(onClick = { showClearFavoritesConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_clear_favorites))
            }
            SettingSwitchRow(
                label = stringResource(R.string.settings_auto_clear_cache),
                checked = settings.autoClearCache,
                onCheckedChange = viewModel::setAutoClearCache
            )
            OutlinedButton(
                onClick = {
                    viewModel.clearCacheNow()
                    cacheClearedMessage = true
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                Text(stringResource(R.string.settings_clear_cache_now))
            }
            if (cacheClearedMessage) {
                Text(
                    stringResource(R.string.settings_cache_cleared),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            SectionTitle(stringResource(R.string.settings_section_refresh))
            Text(stringResource(R.string.settings_refresh_policy), style = MaterialTheme.typography.bodyMedium)
            RefreshPolicyOption(RefreshPolicy.ALWAYS, stringResource(R.string.refresh_always), settings.refreshPolicy, viewModel::setRefreshPolicy)
            RefreshPolicyOption(RefreshPolicy.HOURLY, stringResource(R.string.refresh_hourly), settings.refreshPolicy, viewModel::setRefreshPolicy)
            RefreshPolicyOption(RefreshPolicy.WEEKLY, stringResource(R.string.refresh_weekly), settings.refreshPolicy, viewModel::setRefreshPolicy)
            RefreshPolicyOption(RefreshPolicy.MONTHLY, stringResource(R.string.refresh_monthly), settings.refreshPolicy, viewModel::setRefreshPolicy)
            OutlinedButton(
                onClick = { viewModel.refreshContentNow() },
                enabled = refreshState !is ContentRefreshState.InProgress,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                Text(stringResource(R.string.settings_refresh_now))
            }
            when (val state = refreshState) {
                is ContentRefreshState.InProgress -> {
                    LinearProgressIndicator(
                        progress = { state.completed / state.total.toFloat() },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    Text(
                        stringResource(R.string.settings_refresh_progress, state.completed, state.total),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                ContentRefreshState.Done -> {
                    Text(
                        stringResource(R.string.settings_refresh_done),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                ContentRefreshState.Idle -> Unit
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            SectionTitle(stringResource(R.string.settings_section_parental))
            SettingSwitchRow(
                label = stringResource(R.string.settings_pin_enable),
                checked = settings.pinEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) showPinSetup = true else viewModel.setPin(null)
                }
            )
            if (settings.pinEnabled) {
                TextButton(onClick = { showPinSetup = true }) {
                    Text(stringResource(R.string.settings_pin_set))
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            SectionTitle(stringResource(R.string.settings_section_about))
            val versionName = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "—"
            }
            Text(
                stringResource(R.string.settings_version, versionName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
            )

            Spacer()
        }
    }

    if (showClearFavoritesConfirm) {
        AlertDialog(
            onDismissRequest = { showClearFavoritesConfirm = false },
            title = { Text(stringResource(R.string.settings_confirm_clear_favorites_title)) },
            text = { Text(stringResource(R.string.settings_confirm_clear_favorites_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearFavorites()
                    showClearFavoritesConfirm = false
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearFavoritesConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showPinSetup) {
        PinSetupDialog(
            onConfirm = { newPin ->
                viewModel.setPin(newPin)
                showPinSetup = false
            },
            onDismiss = {
                if (!settings.pinEnabled) { /* left disabled */ }
                showPinSetup = false
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun Spacer() {
    androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun ThemeOption(value: AppTheme, label: String, selected: AppTheme, onSelect: (AppTheme) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        RadioButton(selected = selected == value, onClick = { onSelect(value) })
        Text(label)
    }
}

@Composable
private fun LanguageOption(value: AppLanguage, label: String, selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        RadioButton(selected = selected == value, onClick = { onSelect(value) })
        Text(label)
    }
}

@Composable
private fun RefreshPolicyOption(value: RefreshPolicy, label: String, selected: RefreshPolicy, onSelect: (RefreshPolicy) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        RadioButton(selected = selected == value, onClick = { onSelect(value) })
        Text(label)
    }
}

@Composable
private fun LiveFormatOption(value: LiveStreamFormat, label: String, selected: LiveStreamFormat, onSelect: (LiveStreamFormat) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        RadioButton(selected = selected == value, onClick = { onSelect(value) })
        Text(label)
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PinSetupDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var step by remember { mutableStateOf(1) }
    var firstPin by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val mismatchMessage = stringResource(R.string.pin_mismatch)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (step == 1) R.string.pin_set_title else R.string.pin_confirm_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4) { pin = it; error = null } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                enabled = pin.length == 4,
                onClick = {
                    if (step == 1) {
                        firstPin = pin
                        pin = ""
                        step = 2
                    } else {
                        if (pin == firstPin) {
                            onConfirm(pin)
                        } else {
                            error = mismatchMessage
                            pin = ""
                            step = 1
                        }
                    }
                }
            ) { Text(stringResource(R.string.action_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
