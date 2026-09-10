package com.example.xtreamplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.xtreamplayer.data.local.AppTheme

// Deliberately dark-only: a cinematic streaming app reads as more "branded"
// staying visually consistent regardless of the device's system theme,
// the same choice Netflix/Smarters-style players make. The selectable
// "themes" only swap the accent pair, not the base dark palette.
private fun colorsFor(theme: AppTheme) = accentFor(theme).let { accent ->
    darkColorScheme(
        primary = accent.primary,
        secondary = accent.secondary,
        background = BgDeep,
        surface = Surface,
        surfaceVariant = SurfaceVariant,
        onPrimary = Color.Black,
        onSecondary = Color.White,
        onBackground = OnBg,
        onSurface = OnBg,
        onSurfaceVariant = OnBgMuted,
        error = accent.secondary
    )
}

@Composable
fun XtreamPlayerTheme(theme: AppTheme = AppTheme.CINE_OSCURO, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colorsFor(theme),
        typography = CineTypography,
        content = content
    )
}
