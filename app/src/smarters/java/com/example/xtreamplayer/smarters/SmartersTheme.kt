package com.example.xtreamplayer.smarters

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
 * v3 palette, in the spirit of IPTV Smarters Pro: a navy-to-purple
 * backdrop, big gradient tiles per section, bold uppercase labels and a
 * white outline + slight zoom on the focused element.
 */
object SmartersColors {
    val BgStart = Color(0xFF0B1A44)
    val BgEnd = Color(0xFF2A0E4F)
    val Panel = Color(0x99101A40)
    val PanelSolid = Color(0xFF16214D)
    val PanelHigh = Color(0xFF223066)
    val Accent = Color(0xFF1FD1B5)
    val Text = Color(0xFFFFFFFF)
    val TextMuted = Color(0xFFB4BCD8)
    val TextFaint = Color(0xFF6E7AA3)
    val Divider = Color(0x22FFFFFF)
    val Star = Color(0xFFFFC233)
    val Heart = Color(0xFFFF4D6D)
    val Error = Color(0xFFFF6B6B)

    val LiveGradient = listOf(Color(0xFF1FD1B5), Color(0xFF1173C8))
    val MoviesGradient = listOf(Color(0xFFFF5F6D), Color(0xFFFFA45B))
    val SeriesGradient = listOf(Color(0xFF8E54E9), Color(0xFF4776E6))
    val ButtonGradient = listOf(Color(0xFF1FD1B5), Color(0xFF1599C9))
}

val SmartersBackgroundBrush = Brush.linearGradient(listOf(SmartersColors.BgStart, SmartersColors.BgEnd))

private val SmartersColorScheme = darkColorScheme(
    primary = SmartersColors.Accent,
    secondary = Color(0xFF8E54E9),
    background = SmartersColors.BgStart,
    surface = SmartersColors.PanelSolid,
    surfaceVariant = SmartersColors.PanelHigh,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = SmartersColors.Text,
    onSurface = SmartersColors.Text,
    onSurfaceVariant = SmartersColors.TextMuted,
    error = SmartersColors.Error
)

private val SmartersTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.Black, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = 1.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 1.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp)
)

@Composable
fun SmartersTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SmartersColorScheme, typography = SmartersTypography, content = content)
}
