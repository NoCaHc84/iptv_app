package com.example.xtreamplayer.kodi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** True on narrow (portrait phone) screens, where windows drop the info pane. */
val LocalKodiCompact = staticCompositionLocalOf { false }

/**
 * A Kodi media window: header, a list pane on the left and the focused
 * item's info pane on the right (dropped on narrow screens), footer
 * counter + hint, all over the fanart backdrop.
 */
@Composable
fun KodiWindow(
    title: String,
    path: String? = null,
    fanartUrl: String? = null,
    position: Int = -1,
    total: Int = 0,
    hint: String? = "Mantener pulsado o tecla MENÚ: opciones",
    info: (@Composable ColumnScope.() -> Unit)? = null,
    list: @Composable () -> Unit
) {
    KodiBackground(fanartUrl) {
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
            val compact = maxWidth < 640.dp
            CompositionLocalProvider(LocalKodiCompact provides compact) {
                Column(Modifier.fillMaxSize()) {
                    KodiHeader(title, path)
                    Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = if (compact) 8.dp else 24.dp)) {
                        Box(
                            Modifier
                                .weight(if (compact || info == null) 1f else 0.55f)
                                .fillMaxHeight()
                                .background(KodiColors.Panel, RoundedCornerShape(4.dp))
                        ) {
                            list()
                        }
                        if (!compact && info != null) {
                            Column(
                                Modifier
                                    .weight(0.45f)
                                    .fillMaxHeight()
                                    .padding(start = 28.dp, end = 8.dp),
                                content = info
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        if (hint != null && !compact) {
                            Text(
                                hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = KodiColors.TextFaint,
                                modifier = Modifier.padding(start = 32.dp, top = 10.dp)
                            )
                        }
                        Box(Modifier.weight(1f)) {
                            if (position >= -1 && total > 0) KodiCounter(position.coerceAtLeast(0), total, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

/** Same breakpoint as [KodiWindow], for screens that aren't built on it. */
@Composable
fun isKodiCompact(): Boolean = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 640
