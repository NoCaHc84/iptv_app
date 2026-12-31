package com.example.xtreamplayer.ui.player

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.tvFocusableClickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/** Live gets more attempts (a channel blip is the common case); VOD resumes at the same position on every attempt. */
private const val VLC_MAX_LIVE_RETRIES = 12
private const val VLC_MAX_VOD_RETRIES = 6

/**
 * Playback screen for devices below API 23 (see the Build.VERSION.SDK_INT
 * check in [PlayerScreen] and the minSdk comment in build.gradle.kts), where
 * Media3/ExoPlayer itself isn't supported — libVLC's 3.x line still runs on
 * much older Android. Deliberately smaller in scope than [PlayerScreen]:
 * audio-track selection and VOD resume position are kept (both are features
 * users have actually asked for), but the subtitle picker, screen-size
 * dialog, picture-in-picture/mini-player shrink-on-back, live-channel
 * zapping and the autoplay-next countdown are not — this path exists to
 * rescue specific old hardware that Media3 refuses to run on at all, not to
 * be a second fully-featured player maintained in lockstep with the first.
 */
@Composable
fun VlcPlayerScreen(
    title: String,
    streamUrl: String,
    repository: XtreamRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLive = remember(streamUrl) { PlaybackTuning.isLiveUrl(streamUrl) }

    var isBuffering by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryCount by remember { mutableStateOf(0) }
    var startedCurrent by remember { mutableStateOf(false) }
    var resumeSeekApplied by remember { mutableStateOf(false) }
    var showAudioPicker by remember { mutableStateOf(false) }
    var audioTracks by remember { mutableStateOf<List<MediaPlayer.TrackDescription>>(emptyList()) }

    BackHandler(onBack = onBack)

    // This screen has no native PlayerView controller to steal D-pad focus,
    // but nothing claims initial focus either — without this, the remote's
    // first press (any kind, including a TV remote relayed through
    // HDMI-CEC) can land nowhere. Forcing it onto the audio icon once, on
    // launch, guarantees it's always reachable.
    val audioFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { audioFocusRequester.requestFocus() }
    }

    val libVlc = remember { LibVLC(context, arrayListOf("--network-caching=1500")) }
    val mediaPlayer = remember { MediaPlayer(libVlc) }

    fun openMedia() {
        val media = Media(libVlc, Uri.parse(streamUrl)).apply {
            setHWDecoderEnabled(true, false)
        }
        mediaPlayer.media = media
        media.release()
        mediaPlayer.play()
    }

    fun reload() {
        errorMessage = null
        openMedia()
    }

    fun handleFailure(message: String?) {
        val maxRetries = if (isLive) VLC_MAX_LIVE_RETRIES else VLC_MAX_VOD_RETRIES
        if (retryCount < maxRetries) {
            retryCount++
            val attempt = retryCount
            scope.launch {
                delay(PlaybackTuning.backoffMs(attempt))
                if (retryCount == attempt) reload()
            }
        } else {
            errorMessage = message ?: "No se pudo reproducir el contenido"
        }
    }

    DisposableEffect(mediaPlayer) {
        mediaPlayer.setEventListener { event ->
            when (event.type) {
                MediaPlayer.Event.Playing -> {
                    isBuffering = false
                    retryCount = 0
                    errorMessage = null
                    startedCurrent = true
                    if (!resumeSeekApplied) {
                        resumeSeekApplied = true
                        val key = parseWatchKey(streamUrl)
                        if (key != null) {
                            scope.launch {
                                val saved = repository.getWatchProgress(key.first, key.second)
                                if (saved != null && saved.durationMs > 0 &&
                                    saved.positionMs > 15_000 && saved.positionMs < saved.durationMs * 0.95
                                ) {
                                    mediaPlayer.setTime(saved.positionMs, false)
                                }
                            }
                        }
                    }
                }
                MediaPlayer.Event.Buffering -> isBuffering = event.buffering < 100f
                MediaPlayer.Event.EncounteredError -> handleFailure("Error de reproducción")
                else -> Unit
            }
        }
        onDispose {
            mediaPlayer.setEventListener(null)
            mediaPlayer.stop()
            mediaPlayer.detachViews()
            mediaPlayer.release()
            libVlc.release()
        }
    }

    // Buffering-based stall watchdog — same idea as PlayerScreen's: a stream
    // can sit "buffering" forever without ever raising an error.
    LaunchedEffect(isBuffering, retryCount) {
        if (!isBuffering || errorMessage != null) return@LaunchedEffect
        delay(if (startedCurrent) PlaybackTuning.STALL_TIMEOUT_MS else PlaybackTuning.FIRST_START_TIMEOUT_MS)
        if (isBuffering && errorMessage == null) handleFailure("La transmisión dejó de responder")
    }

    // Frozen-frame watchdog — same idea as PlayerScreen's: polls whether
    // playback position is actually advancing, independent of isBuffering.
    LaunchedEffect(mediaPlayer) {
        var lastPosition = -1L
        var stuckSinceMs = -1L
        while (true) {
            delay(PlaybackTuning.FROZEN_FRAME_POLL_INTERVAL_MS)
            if (mediaPlayer.isPlaying && errorMessage == null) {
                val position = mediaPlayer.time
                if (position == lastPosition) {
                    if (stuckSinceMs == -1L) {
                        stuckSinceMs = System.currentTimeMillis()
                    } else if (System.currentTimeMillis() - stuckSinceMs >= PlaybackTuning.FROZEN_FRAME_TIMEOUT_MS) {
                        stuckSinceMs = -1L
                        lastPosition = -1L
                        handleFailure("La imagen se congeló")
                        continue
                    }
                } else {
                    stuckSinceMs = -1L
                }
                lastPosition = position
            } else {
                lastPosition = -1L
                stuckSinceMs = -1L
            }
        }
    }

    // Checkpoints resume position periodically, same interval as PlayerScreen.
    LaunchedEffect(Unit) {
        val key = parseWatchKey(streamUrl) ?: return@LaunchedEffect
        while (true) {
            delay(WATCH_PROGRESS_SAVE_INTERVAL_MS)
            if (mediaPlayer.isPlaying) {
                val duration = mediaPlayer.length.takeIf { it > 0 } ?: 0L
                repository.updateWatchPosition(key.first, key.second, mediaPlayer.time, duration)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = {
                VLCVideoLayout(it).apply {
                    mediaPlayer.attachViews(this, null, true, false)
                    openMedia()
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && errorMessage == null) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }

        errorMessage?.let {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = "$title: $it", color = Color.White)
                Button(
                    onClick = { retryCount = 0; reload() },
                    modifier = Modifier.padding(top = 12.dp)
                ) { Text("Reintentar") }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon + tvFocusableClickable (not IconButton) so a D-pad-focused
            // button over the video is actually visible to the remote user.
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver",
                tint = Color.White,
                modifier = Modifier.tvFocusableClickable(onClick = onBack).padding(12.dp)
            )
            Text(
                title,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            Icon(
                Icons.Filled.Audiotrack,
                contentDescription = "Audio",
                tint = Color.White,
                modifier = Modifier
                    .focusRequester(audioFocusRequester)
                    .tvFocusableClickable(onClick = {
                        audioTracks = mediaPlayer.audioTracks?.toList().orEmpty()
                        showAudioPicker = true
                    })
                    .padding(12.dp)
            )
        }
    }

    if (showAudioPicker) {
        val currentTrackId = mediaPlayer.audioTrack
        AlertDialog(
            onDismissRequest = { showAudioPicker = false },
            title = { Text("Audio") },
            text = {
                Column {
                    if (audioTracks.isEmpty()) {
                        Text("No hay pistas disponibles")
                    }
                    audioTracks.forEach { track ->
                        TrackRow(label = track.name, selected = track.id == currentTrackId) {
                            mediaPlayer.setAudioTrack(track.id)
                            showAudioPicker = false
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioPicker = false }) { Text("Cerrar") }
            }
        )
    }
}
