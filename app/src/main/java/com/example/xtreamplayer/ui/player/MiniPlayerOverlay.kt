package com.example.xtreamplayer.ui.player

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.example.xtreamplayer.data.remote.NetworkModule
import com.example.xtreamplayer.ui.common.tvFocusableClickable

/**
 * Floating preview shown over whatever screen the user navigated to after
 * backing out of [PlayerScreen] — a separate, small ExoPlayer instance
 * (simpler and more robust than trying to hand one player/surface back and
 * forth between two differently-sized views). Renders nothing when
 * [MiniPlayerState] isn't active, so it's safe to always include in the
 * composition root.
 *
 * The preview (tap to expand) and the dismiss control are stacked
 * vertically rather than overlapping icons in a corner — two small adjacent
 * targets are unreliable to reach with a TV D-pad; two full-width targets
 * stacked top/bottom are not.
 */
@Composable
fun MiniPlayerOverlay(modifier: Modifier = Modifier, onExpand: () -> Unit) {
    if (!MiniPlayerState.isActive) return

    val context = LocalContext.current
    val url = MiniPlayerState.url
    val title = MiniPlayerState.title

    val exoPlayer = remember(url) {
        val dataSourceFactory = OkHttpDataSource.Factory(NetworkModule.mediaOkHttpClient)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(url)))
                playWhenReady = true
                prepare()
            }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Column(
        horizontalAlignment = Alignment.End,
        modifier = modifier.padding(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 176.dp, height = 99.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .tvFocusableClickable(RoundedCornerShape(12.dp), onClick = onExpand)
        ) {
            AndroidView(
                factory = { PlayerView(it).apply { player = exoPlayer; useController = false } },
                modifier = Modifier.size(width = 176.dp, height = 99.dp)
            )
            Text(
                title,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(8.dp))
                .tvFocusableClickable(RoundedCornerShape(8.dp)) { MiniPlayerState.clear() }
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Cerrar", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 4.dp))
        }
    }
}
