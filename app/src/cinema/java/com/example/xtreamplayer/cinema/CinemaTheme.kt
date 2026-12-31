package com.example.xtreamplayer.cinema

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * v5 palette: warm black backdrop with a single gold accent, in the spirit
 * of a cinema marquee — the opposite end of the color wheel from v2
 * (blue), v3 (navy/purple) and v4 (violet/magenta), so this is the one
 * skin that doesn't read as "another cool-toned dashboard".
 */
object CinemaColors {
    val BgDeep = Color(0xFF0A0806)
    val Panel = Color(0xFF15110C)
    val PanelHigh = Color(0xFF1C150E)
    val Accent = Color(0xFFE0A449)
    val AccentBright = Color(0xFFF4C572)
    val AccentDim = Color(0xFFC9792B)
    val Text = Color(0xFFF5EFE6)
    val TextMuted = Color(0xFFB8A891)
    val TextFaint = Color(0xFF6B5A41)
    val Divider = Color(0x22FFFFFF)
    val Live = Color(0xFFE23B3B)
    val Star = Color(0xFFFACC15)
}

private val CinemaColorScheme = darkColorScheme(
    primary = CinemaColors.Accent,
    secondary = CinemaColors.AccentDim,
    background = CinemaColors.BgDeep,
    surface = CinemaColors.Panel,
    surfaceVariant = CinemaColors.PanelHigh,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = CinemaColors.Text,
    onSurface = CinemaColors.Text,
    onSurfaceVariant = CinemaColors.TextMuted,
    error = CinemaColors.Live
)

// Bold, condensed-feeling weights with a touch of letter-spacing on
// headings/titles for a "marquee" feel, without bundling a custom font.
private val CinemaTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.Black, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = 0.5.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = 0.5.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = 0.3.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = 0.2.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.8.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.5.sp)
)

@Composable
fun CinemaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = CinemaColorScheme, typography = CinemaTypography, content = content)
}
