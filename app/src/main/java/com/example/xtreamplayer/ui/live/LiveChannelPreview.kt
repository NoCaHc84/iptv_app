package com.example.xtreamplayer.ui.live

import com.example.xtreamplayer.ui.player.PlaybackTuning
import com.example.xtreamplayer.ui.player.keepScreenOnWhilePlaying
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LiveTv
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.xtreamplayer.data.model.EpgListing
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.decodeEpgText
import com.example.xtreamplayer.ui.common.tvFocusableClickable

/**
 * A live, always-on preview of whichever channel is currently selected in the
 * list/guide below — a separate small ExoPlayer instance (same approach as
 * the mini-player overlay) rather than sharing one player between preview
 * and full screen, since re-parenting a Surface between two very differently
 * sized views is more fragile than just letting the full-screen PlayerScreen
 * start fresh when the user expands.
 *
 * The whole box is one big tap target (expand to full screen) instead of a
 * small corner icon — a lesson learned the hard way from the login screen's
 * unreachable password-eye icon on a TV remote.
 */
@Composable
fun LiveChannelPreview(
    streamUrl: String?,
    channelName: String?,
    iconUrl: String?,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color.Black)
            .then(if (streamUrl != null) Modifier.tvFocusableClickable(onClick = onExpand) else Modifier)
    ) {
        if (streamUrl == null) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Filled.LiveTv, contentDescription = null, tint = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(40.dp))
                Text("Elige un canal", color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 8.dp))
            }
            return@Box
        }

        // Media3/ExoPlayer only supports API 23+ (see the minSdk comment in
        // build.gradle.kts) — below that, skip the live decode here rather
        // than adding a second libVLC preview player; the full-screen
        // VlcPlayerScreen (reached via onExpand) is the one path old devices
        // need to actually work, not this always-on muted preview tile.
        if (Build.VERSION.SDK_INT < 23) {
            if (iconUrl != null) {
                AsyncImage(
                    model = iconUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(48.dp)
                )
            }
        } else {
            val context = LocalContext.current
            val exoPlayer = remember(streamUrl) {
                PlaybackTuning.create(context, lightweight = true)
                    .apply {
                        setMediaItem(MediaItem.fromUri(Uri.parse(streamUrl)))
                        playWhenReady = true
                        prepare()
                    }
            }
            DisposableEffect(exoPlayer) {
                val detach = PlaybackTuning.attachAutoRecover(exoPlayer, streamUrl)
                onDispose {
                    detach()
                    exoPlayer.release()
                }
            }

            AndroidView(
                factory = { PlayerView(it).apply { player = exoPlayer; useController = false; keepScreenOnWhilePlaying(exoPlayer) } },
                update = { it.player = exoPlayer },
                modifier = Modifier.fillMaxSize()
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
            Text(
                "EN VIVO",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 6.dp)
            )
        }

        Icon(
            Icons.Filled.Fullscreen,
            contentDescription = "Pantalla completa",
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(4.dp)
                .size(18.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            if (iconUrl != null) {
                AsyncImage(model = iconUrl, contentDescription = null, modifier = Modifier.size(22.dp))
            }
            Text(
                channelName.orEmpty(),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/**
 * "Now playing / up next" companion panel next to (wide layouts) or below
 * (narrow layouts) the preview — reads from the same short-EPG lookup the
 * channel list used to show per-row, now scoped to just the one selected
 * channel so switching channels only ever costs one EPG call, not one per
 * visible row.
 */
@Composable
fun NowPlayingPanel(
    channelName: String?,
    epgState: UiState<List<EpgListing>>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (channelName == null) return@Column
        val listings = (epgState as? UiState.Success)?.data.orEmpty()
        val now = listings.getOrNull(0)
        val next = listings.getOrNull(1)

        Text(
            channelName,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (now != null) {
            Text(
                decodeEpgText(now.title),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${formatEpgTime(now.start)} - ${formatEpgTime(now.end)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (epgState is UiState.Loading) {
            Text("Cargando programación…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text("Sin información de programación", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (next != null) {
            Text(
                "A continuación: ${decodeEpgText(next.title)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatEpgTime(raw: String?): String {
    if (raw.isNullOrBlank()) return "--:--"
    return if (raw.length >= 16) raw.substring(11, 16) else raw
}
