package com.example.xtreamplayer.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.xtreamplayer.data.local.AppTheme

// Always-dark base shared by every theme option — a cinematic near-black
// background rather than a light/dark-adaptive Material app, in the spirit
// of streaming apps like Netflix/Smarters. Only the accent pair changes
// between the selectable themes below.
val BgDeep = Color(0xFF0A0A0F)
val Surface = Color(0xFF15151C)
val SurfaceVariant = Color(0xFF1F1F29)
val OnBg = Color(0xFFF2F1F5)
val OnBgMuted = Color(0xFFA9A8B5)

// "Cine Oscuro" (default) — amber/red, the original brand accent kept as
// the default in-app theme even after the NXP rebrand (icon/logo moved to
// a new indigo/teal mark, but this warm pair still reads well in the UI).
val AccentAmber = Color(0xFFFFB300)
val AccentRed = Color(0xFFE5493A)

// "Ártico" — cool blue/cyan.
val AccentArcticPrimary = Color(0xFF4FC3F7)
val AccentArcticSecondary = Color(0xFF0288D1)

// "Esmeralda" — green.
val AccentEmeraldPrimary = Color(0xFF66BB6A)
val AccentEmeraldSecondary = Color(0xFF2E7D32)

data class AccentPair(val primary: Color, val secondary: Color)

fun accentFor(theme: AppTheme): AccentPair = when (theme) {
    AppTheme.CINE_OSCURO -> AccentPair(AccentAmber, AccentRed)
    AppTheme.ARTICO -> AccentPair(AccentArcticPrimary, AccentArcticSecondary)
    AppTheme.ESMERALDA -> AccentPair(AccentEmeraldPrimary, AccentEmeraldSecondary)
}

fun scrimGradient(bottomColor: Color = BgDeep) = Brush.verticalGradient(
    colors = listOf(Color.Transparent, bottomColor.copy(alpha = 0.85f), bottomColor)
)
