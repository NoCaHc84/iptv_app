package com.example.xtreamplayer.nova

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * v4 palette: a near-black, purple-tinted "streaming hub" look — deep
 * violet panels, a magenta accent for selection/branding, and a red "LIVE"
 * badge, in the spirit of the dashboard-style Android TV players this skin
 * is modeled after.
 */
object NovaColors {
    val BgDeep = Color(0xFF0B0612)
    val Panel = Color(0xFF150A24)
    val PanelHigh = Color(0xFF23103A)
    val Accent = Color(0xFFD946EF)
    val AccentDim = Color(0xFF9333EA)
    val Text = Color(0xFFF5EEFB)
    val TextMuted = Color(0xFFB9A8D0)
    val TextFaint = Color(0xFF7A6B90)
    val Divider = Color(0x22FFFFFF)
    val Live = Color(0xFFE11D48)
    val Star = Color(0xFFFACC15)
}

private val NovaColorScheme = darkColorScheme(
    primary = NovaColors.Accent,
    secondary = NovaColors.AccentDim,
    background = NovaColors.BgDeep,
    surface = NovaColors.Panel,
    surfaceVariant = NovaColors.PanelHigh,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = NovaColors.Text,
    onSurface = NovaColors.Text,
    onSurfaceVariant = NovaColors.TextMuted,
    error = NovaColors.Live
)

private val NovaTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.Black, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = 0.5.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp)
)

@Composable
fun NovaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = NovaColorScheme, typography = NovaTypography, content = content)
}
