package com.example.xtreamplayer.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.xtreamplayer.XtreamApp
import com.example.xtreamplayer.data.local.AppSettingsRepository

/** Small helper so screens don't each re-cast applicationContext to XtreamApp. */
@Composable
fun rememberSettingsRepository(): AppSettingsRepository {
    val context = LocalContext.current.applicationContext as XtreamApp
    return remember { context.settingsRepository }
}
