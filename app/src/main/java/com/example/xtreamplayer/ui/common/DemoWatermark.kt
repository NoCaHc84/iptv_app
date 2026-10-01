package com.example.xtreamplayer.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Big diagonal "VERSIÓN DEMO" stamp drawn over every screen (player
 * included) of the demo flavor, so a build handed out for presentations
 * can't pass for the real app in screenshots or screen recordings. Pure
 * drawing — no clickable/focusable modifiers — so touches and D-pad focus
 * go straight through to the app underneath.
 */
@Composable
fun DemoWatermark(remaining: String? = null, modifier: Modifier = Modifier) {
    val shadow = Shadow(color = Color.Black.copy(alpha = 0.35f), blurRadius = 8f)
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.rotate(-28f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "VERSIÓN DEMO",
                style = TextStyle(
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp,
                    color = Color.White.copy(alpha = 0.22f),
                    shadow = shadow
                ),
                maxLines = 1,
                softWrap = false
            )
            Text(
                "Solo para presentación · no apta para uso comercial",
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.22f), shadow = shadow),
                modifier = Modifier.padding(top = 4.dp)
            )
            if (remaining != null) {
                Text(
                    "Tiempo restante: $remaining",
                    style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.30f), shadow = shadow),
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}
