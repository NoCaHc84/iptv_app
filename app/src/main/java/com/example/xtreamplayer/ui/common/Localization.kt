package com.example.xtreamplayer.ui.common

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.example.xtreamplayer.data.local.AppLanguage
import java.util.Locale

/**
 * Overrides [LocalContext] with a locale-adjusted configuration context so
 * `stringResource()` picks up the chosen in-app language regardless of the
 * device's system language — without pulling in AppCompat just for
 * per-app locale support.
 */
@Composable
fun LocalizedContent(language: AppLanguage, content: @Composable () -> Unit) {
    val base = LocalContext.current
    val localizedContext = remember(language) {
        val locale = Locale(language.tag)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        base.createConfigurationContext(config)
    }
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration
    ) {
        content()
    }
}
