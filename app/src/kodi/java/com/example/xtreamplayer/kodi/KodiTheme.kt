package com.example.xtreamplayer.kodi

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Palette modeled on Kodi's default "Estuary" skin: a deep blue-black
 * backdrop, flat panels, and a single light-blue accent used for the
 * focused item. Unlike the classic skin there are no selectable accent
 * themes — the whole point of v2 is to look like Kodi.
 */
object KodiColors {
    val BgTop = Color(0xFF0F1D2B)
    val BgBottom = Color(0xFF05090E)
    val Panel = Color(0xCC0B141D)
    val PanelSolid = Color(0xFF101C27)
    val Accent = Color(0xFF12B2E7)
    val AccentDim = Color(0xFF0D7FA6)
    val Text = Color(0xFFF2F4F7)
    val TextMuted = Color(0xFF9BA7B4)
    val TextFaint = Color(0xFF5F6B78)
    val Divider = Color(0x22FFFFFF)
    val Star = Color(0xFFFFC107)
    val Error = Color(0xFFEF5350)
}

val KodiBackgroundBrush = Brush.verticalGradient(listOf(KodiColors.BgTop, KodiColors.BgBottom))

private val KodiColorScheme = darkColorScheme(
    primary = KodiColors.Accent,
    secondary = KodiColors.AccentDim,
    background = KodiColors.BgBottom,
    surface = KodiColors.PanelSolid,
    surfaceVariant = Color(0xFF172634),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = KodiColors.Text,
    onSurface = KodiColors.Text,
    onSurfaceVariant = KodiColors.TextMuted,
    error = KodiColors.Error
)

// Kodi's lists are text-first: larger, lighter-weight labels than the
// classic skin's bold poster-centric look.
private val KodiTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.Light, fontSize = 34.sp, lineHeight = 40.sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.Light, fontSize = 30.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 19.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
)

@Composable
fun KodiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = KodiColorScheme, typography = KodiTypography, content = content)
}
