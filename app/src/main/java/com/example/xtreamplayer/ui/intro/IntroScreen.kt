package com.example.xtreamplayer.ui.intro

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xtreamplayer.R
import kotlinx.coroutines.delay

private const val LOGO_ANIM_MS = 500
private const val GREETING_ANIM_MS = 400
private const val HOLD_AFTER_GREETING_MS = 1000L

/**
 * Brief, skippable, personalized intro shown once right after a fresh login
 * (not on session-restore/app-resume, which would make it friction instead
 * of polish) — logo scales/fades in, then a greeting with the username, then
 * auto-advances to Home. Tapping anywhere skips straight there.
 */
@Composable
fun IntroScreen(username: String, onFinished: () -> Unit) {
    var logoVisible by remember { mutableStateOf(false) }
    var greetingVisible by remember { mutableStateOf(false) }

    val logoScale by animateFloatAsState(
        targetValue = if (logoVisible) 1f else 0.7f,
        animationSpec = tween(LOGO_ANIM_MS, easing = FastOutSlowInEasing),
        label = "introLogoScale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (logoVisible) 1f else 0f,
        animationSpec = tween(LOGO_ANIM_MS),
        label = "introLogoAlpha"
    )
    val greetingAlpha by animateFloatAsState(
        targetValue = if (greetingVisible) 1f else 0f,
        animationSpec = tween(GREETING_ANIM_MS),
        label = "introGreetingAlpha"
    )

    LaunchedEffect(Unit) {
        logoVisible = true
        delay(LOGO_ANIM_MS.toLong())
        greetingVisible = true
        delay(HOLD_AFTER_GREETING_MS)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable { onFinished() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.brand_mark),
                contentDescription = "NXP",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(110.dp)
                    .scale(logoScale)
                    .alpha(logoAlpha)
            )
            Text(
                text = "NXP",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .alpha(logoAlpha)
            )
            if (username.isNotBlank()) {
                Text(
                    text = "¡Hola, $username!",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .alpha(greetingAlpha)
                )
            }
        }
    }
}
