package com.example.xtreamplayer.ui.player

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.xtreamplayer.BuildConfig
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.local.WatchType
import com.example.xtreamplayer.data.remote.NetworkModule
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import kotlinx.coroutines.launch
import java.util.Locale

/** Network hiccups on IPTV streams are common and usually transient — retry
 *  a couple of times automatically before giving up and showing the error
 *  screen, instead of making the user back out and re-enter to recover. */
private const val MAX_PLAYBACK_RETRIES = 2
private const val PLAYBACK_RETRY_DELAY_MS = 1500L

/** How often playback position is checkpointed to disk for "resume playback". */
private const val WATCH_PROGRESS_SAVE_INTERVAL_MS = 10_000L
private const val AUTOPLAY_COUNTDOWN_SECONDS = 10

private data class TrackOption(
    val group: Tracks.Group,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean
)

/**
 * Content pulled from Xtream panels is a grab bag of rips with inconsistent
 * audio/subtitle authoring, and ExoPlayer defaults to picking one track
 * silently (subtitles off, first audio track) with no visible way to
 * change it — which reads as "the app doesn't load subtitles/audio" even
 * when the alternate tracks are present in the stream. This screen exposes
 * them explicitly instead of relying on the easy-to-miss settings-gear
 * menu buried in PlayerView's default controls.
 */
/** VOD movies and series episodes have Xtream stream URLs shaped like
 *  `.../movie/{user}/{pass}/{id}.{ext}` and `.../series/{user}/{pass}/{id}.{ext}`
 *  — parsed here instead of threading a type/id through every screen's
 *  onPlay call site, so resume-position tracking stays confined to this
 *  screen. Live TV (`.../live/...`) has no notion of resuming and returns null. */
private val MOVIE_URL_PATTERN = Regex("/movie/[^/]+/[^/]+/([^./]+)\\.")
private val EPISODE_URL_PATTERN = Regex("/series/[^/]+/[^/]+/([^./]+)\\.")

private fun parseWatchKey(url: String): Pair<WatchType, String>? {
    MOVIE_URL_PATTERN.find(url)?.let { return WatchType.VOD to it.groupValues[1] }
    EPISODE_URL_PATTERN.find(url)?.let { return WatchType.EPISODE to it.groupValues[1] }
    return null
}

@Composable
fun PlayerScreen(
    title: String,
    streamUrl: String,
    repository: XtreamRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var currentTitle by remember { mutableStateOf(title) }
    var currentUrl by remember { mutableStateOf(streamUrl) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var tracks by remember { mutableStateOf(Tracks.EMPTY) }
    // Mirrors PlayerView's own native controller visibility (tap/remote to
    // show, auto-hides after a few seconds) so our back/settings buttons
    // fade with the rest of the controls instead of sitting on screen
    // permanently and covering the video.
    var controlsVisible by remember { mutableStateOf(true) }
    var showSettingsMenu by remember { mutableStateOf(false) }
    var showAudioPicker by remember { mutableStateOf(false) }
    var showSubtitlePicker by remember { mutableStateOf(false) }
    var showResizeModePicker by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var autoSubtitleApplied by remember(currentUrl) { mutableStateOf(false) }
    var zapBannerText by remember { mutableStateOf<String?>(null) }
    var retryCount by remember { mutableStateOf(0) }
    var resumeSeekApplied by remember(currentUrl) { mutableStateOf(false) }
    var autoplayCountdown by remember { mutableStateOf<Int?>(null) }
    // Counts total actual-playback seconds across the whole screen (not reset
    // by zapping/autoplay to a new title), so switching channels can't be used
    // to dodge the limit. Only meaningful in the "demo" build flavor.
    var demoSecondsPlayed by remember { mutableStateOf(0) }
    var demoLimitReached by remember { mutableStateOf(false) }
    val settings by rememberSettingsRepository().settingsFlow.collectAsState(initial = AppSettingsState())
    val scope = rememberCoroutineScope()

    // Back press shrinks into the in-app mini-player instead of trying system
    // PiP — some TV boxes/projectors don't support PiP reliably (or at all),
    // while the mini-player is just a Compose overlay that works everywhere.
    // System PiP is still used, separately, when the user leaves the app
    // entirely (see onUserLeaveHint in MainActivity via PipState). Movies and
    // series always reach this screen through a poster+info preview (VOD/
    // series "quick view" or the category grid's own detail step), so
    // whichever list started playback — or that preview screen — is what
    // this pops back to.
    val handleBack = {
        MiniPlayerState.activate(currentTitle, currentUrl)
        onBack()
    }
    BackHandler(onBack = handleBack)

    // Not keyed on streamUrl: zapping mutates this same player's media item
    // in place (see playUrl below) rather than tearing down and recreating
    // the whole screen/player for every channel change, which would cause
    // a jarring black-screen flash on every swipe.
    val trackSelector = remember { DefaultTrackSelector(context) }

    val exoPlayer = remember {
        val dataSourceFactory = OkHttpDataSource.Factory(NetworkModule.mediaOkHttpClient)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setTrackSelector(trackSelector)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(streamUrl)))
                playWhenReady = true
                prepare()
            }
    }

    fun playUrl(newTitle: String, newUrl: String) {
        currentTitle = newTitle
        currentUrl = newUrl
        tracks = Tracks.EMPTY
        errorMessage = null
        retryCount = 0
        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(newUrl)))
        exoPlayer.playWhenReady = true
        exoPlayer.prepare()
    }

    fun zap(direction: Int) {
        val channels = ZapState.channels
        if (channels.size <= 1) return
        val newIndex = (ZapState.currentIndex + direction + channels.size) % channels.size
        ZapState.currentIndex = newIndex
        val channel = channels[newIndex]
        playUrl(channel.title, channel.url)
        zapBannerText = channel.title
    }

    LaunchedEffect(zapBannerText) {
        if (zapBannerText != null) {
            kotlinx.coroutines.delay(2500)
            zapBannerText = null
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    retryCount = 0
                    if (!resumeSeekApplied) {
                        resumeSeekApplied = true
                        val key = parseWatchKey(currentUrl)
                        if (key != null) {
                            scope.launch {
                                val saved = repository.getWatchProgress(key.first, key.second)
                                // Only worth resuming if it's meaningfully in and not already finished.
                                if (saved != null && saved.durationMs > 0 &&
                                    saved.positionMs > 15_000 && saved.positionMs < saved.durationMs * 0.95
                                ) {
                                    exoPlayer.seekTo(saved.positionMs)
                                }
                            }
                        }
                    }
                }
                if (playbackState == Player.STATE_ENDED && AutoplayState.hasNext()) {
                    autoplayCountdown = AUTOPLAY_COUNTDOWN_SECONDS
                }
            }

            override fun onTracksChanged(newTracks: Tracks) {
                tracks = newTracks
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                if (retryCount < MAX_PLAYBACK_RETRIES) {
                    retryCount++
                    scope.launch {
                        kotlinx.coroutines.delay(PLAYBACK_RETRY_DELAY_MS)
                        errorMessage = null
                        exoPlayer.prepare()
                    }
                } else {
                    errorMessage = error.message ?: "No se pudo reproducir el contenido"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    val audioOptions = trackOptionsFor(tracks, C.TRACK_TYPE_AUDIO)
    val subtitleOptions = trackOptionsFor(tracks, C.TRACK_TYPE_TEXT)
    val subtitlesActive = subtitleOptions.any { it.isSelected }

    fun selectTrack(option: TrackOption) {
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.trackIndex))
            .setTrackTypeDisabled(option.group.type, false)
            .build()
    }

    fun disableSubtitles() {
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    LaunchedEffect(subtitleOptions, settings.subtitlesDefaultOn) {
        if (settings.subtitlesDefaultOn && !autoSubtitleApplied && subtitleOptions.isNotEmpty() && !subtitlesActive) {
            selectTrack(subtitleOptions.first())
            autoSubtitleApplied = true
        }
    }

    DisposableEffect(Unit) {
        PipState.isPlaybackActive = true
        MiniPlayerState.clear()
        onDispose { PipState.isPlaybackActive = false }
    }

    // Checkpoints resume position periodically rather than only on exit —
    // survives the app/process getting killed mid-playback, at the cost of
    // up to one interval of imprecision in where playback resumes from.
    LaunchedEffect(currentUrl) {
        val key = parseWatchKey(currentUrl) ?: return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(WATCH_PROGRESS_SAVE_INTERVAL_MS)
            if (exoPlayer.isPlaying) {
                val duration = exoPlayer.duration.takeIf { it > 0 } ?: 0L
                repository.updateWatchPosition(key.first, key.second, exoPlayer.currentPosition, duration)
            }
        }
    }

    LaunchedEffect(autoplayCountdown) {
        val remaining = autoplayCountdown ?: return@LaunchedEffect
        if (remaining <= 0) {
            val next = AutoplayState.advance()
            autoplayCountdown = null
            if (next != null) playUrl(next.title, next.url)
        } else {
            kotlinx.coroutines.delay(1000)
            autoplayCountdown = remaining - 1
        }
    }

    // Demo build only: counts actual-playback seconds for the whole screen
    // (zapping/autoplay doesn't reset it) and pauses with a clear notice once
    // the trial limit is reached. 0 disables it (the app-wide DemoTrial hour
    // is the main demo limit).
    if (BuildConfig.IS_DEMO_BUILD && BuildConfig.DEMO_PLAYBACK_LIMIT_SECONDS > 0) {
        LaunchedEffect(Unit) {
            while (demoSecondsPlayed < BuildConfig.DEMO_PLAYBACK_LIMIT_SECONDS) {
                kotlinx.coroutines.delay(1000)
                if (exoPlayer.isPlaying) demoSecondsPlayed++
            }
            exoPlayer.pause()
            demoLimitReached = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    player = exoPlayer
                    useController = true
                    // We provide our own Audio/Subtitles picker, so the
                    // redundant native CC toggle would just be confusing.
                    setShowSubtitleButton(false)
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener { visibility ->
                            controlsVisible = visibility == android.view.View.VISIBLE
                        }
                    )
                    // Swipe up/down to zap channels, live-TV only (ZapState
                    // is empty for VOD/series). Hooked as a raw touch
                    // listener directly on the native PlayerView — rather
                    // than a Compose pointerInput on the wrapping AndroidView
                    // — so it composes reliably with PlayerView's own touch
                    // handling (tap to show/hide controls) instead of the two
                    // fighting over the gesture.
                    setOnTouchListener(object : android.view.View.OnTouchListener {
                        var startY = 0f
                        override fun onTouch(v: android.view.View, event: android.view.MotionEvent): Boolean {
                            when (event.action) {
                                android.view.MotionEvent.ACTION_DOWN -> startY = event.y
                                android.view.MotionEvent.ACTION_UP -> {
                                    val deltaY = startY - event.y
                                    if (kotlin.math.abs(deltaY) > 120f && ZapState.channels.size > 1) {
                                        zap(if (deltaY > 0) 1 else -1)
                                        return true
                                    }
                                }
                            }
                            return false
                        }
                    })
                }
            },
            update = { view -> view.resizeMode = resizeMode },
            modifier = Modifier.fillMaxSize()
        )
        if (isBuffering && errorMessage == null) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
        errorMessage?.let {
            Text(
                text = "$currentTitle: $it",
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // A visible back control, not just the hardware/gesture back press —
        // on a TV remote or for a less tech-savvy viewer, "how do I get out
        // of this" shouldn't depend on knowing the device's back gesture.
        // Fades with the rest of the native controls (tap/remote to bring
        // back) instead of permanently covering part of the video.
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                IconButton(onClick = handleBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                IconButton(onClick = { showSettingsMenu = true }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Ajustes del reproductor", tint = Color.White)
                }
            }
        }

        zapBannerText?.let { channelName ->
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(channelName, color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
        }

        autoplayCountdown?.let { seconds ->
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(32.dp)
                    .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Siguiente episodio en $seconds s", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { autoplayCountdown = null }) { Text("Cancelar") }
                    Button(onClick = {
                        val next = AutoplayState.advance()
                        autoplayCountdown = null
                        if (next != null) playUrl(next.title, next.url)
                    }) { Text("Reproducir ahora") }
                }
            }
        }

        if (BuildConfig.IS_DEMO_BUILD && !demoLimitReached) {
            Text(
                "DEMO",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        if (demoLimitReached) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Versión demo", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Se acabó el tiempo de prueba para este video.",
                        color = Color.White,
                        modifier = Modifier.padding(top = 8.dp, start = 24.dp, end = 24.dp)
                    )
                    Button(onClick = onBack, modifier = Modifier.padding(top = 20.dp)) { Text("Volver") }
                }
            }
        }
    }

    if (showSettingsMenu) {
        PlayerSettingsMenu(
            onAudio = { showSettingsMenu = false; showAudioPicker = true },
            onSubtitles = { showSettingsMenu = false; showSubtitlePicker = true },
            onScreenSize = { showSettingsMenu = false; showResizeModePicker = true },
            onDismiss = { showSettingsMenu = false }
        )
    }
    if (showAudioPicker) {
        TrackPickerDialog(
            title = "Audio",
            options = audioOptions,
            allowNone = false,
            onSelect = { selectTrack(it) },
            onDismiss = { showAudioPicker = false }
        )
    }
    if (showSubtitlePicker) {
        TrackPickerDialog(
            title = "Subtítulos",
            options = subtitleOptions,
            allowNone = true,
            noneSelected = !subtitlesActive,
            onSelect = { selectTrack(it) },
            onSelectNone = { disableSubtitles() },
            onDismiss = { showSubtitlePicker = false }
        )
    }
    if (showResizeModePicker) {
        ResizeModeDialog(
            current = resizeMode,
            onSelect = { resizeMode = it },
            onDismiss = { showResizeModePicker = false }
        )
    }
}

@Composable
private fun PlayerSettingsMenu(
    onAudio: () -> Unit,
    onSubtitles: () -> Unit,
    onScreenSize: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajustes") },
        text = {
            Column {
                SettingsMenuRow(Icons.Filled.Audiotrack, "Audio", onAudio)
                SettingsMenuRow(Icons.Filled.ClosedCaption, "Subtítulos", onSubtitles)
                SettingsMenuRow(Icons.Filled.AspectRatio, "Tamaño de pantalla", onScreenSize)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
private fun SettingsMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, modifier = Modifier.padding(start = 16.dp).weight(1f))
        Icon(Icons.Filled.ChevronRight, contentDescription = null)
    }
}

private data class ResizeOption(val mode: Int, val label: String)

private val RESIZE_OPTIONS = listOf(
    ResizeOption(AspectRatioFrameLayout.RESIZE_MODE_FIT, "Ajustar (con bandas negras)"),
    ResizeOption(AspectRatioFrameLayout.RESIZE_MODE_ZOOM, "Recortar (llena la pantalla)"),
    ResizeOption(AspectRatioFrameLayout.RESIZE_MODE_FILL, "Estirar")
)

@Composable
private fun ResizeModeDialog(current: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tamaño de pantalla") },
        text = {
            Column {
                RESIZE_OPTIONS.forEach { option ->
                    TrackRow(label = option.label, selected = current == option.mode) {
                        onSelect(option.mode)
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

private fun trackOptionsFor(tracks: Tracks, type: Int): List<TrackOption> {
    val options = mutableListOf<TrackOption>()
    var index = 0
    tracks.groups.filter { it.type == type }.forEach { group ->
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            options.add(
                TrackOption(
                    group = group,
                    trackIndex = i,
                    label = trackLabel(group.getTrackFormat(i), index),
                    isSelected = group.isTrackSelected(i)
                )
            )
            index++
        }
    }
    return options
}

private fun trackLabel(format: Format, fallbackIndex: Int): String {
    val label = format.label
    val lang = format.language
    return when {
        !label.isNullOrBlank() -> label
        !lang.isNullOrBlank() && lang != "und" -> runCatching {
            Locale(lang).displayLanguage.replaceFirstChar { it.uppercase() }
        }.getOrDefault(lang)
        else -> "Pista ${fallbackIndex + 1}"
    }
}

@Composable
private fun TrackPickerDialog(
    title: String,
    options: List<TrackOption>,
    allowNone: Boolean,
    noneSelected: Boolean = false,
    onSelect: (TrackOption) -> Unit,
    onSelectNone: () -> Unit = {},
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (allowNone) {
                    TrackRow(label = "Ninguno", selected = noneSelected) {
                        onSelectNone()
                        onDismiss()
                    }
                }
                options.forEach { option ->
                    TrackRow(label = option.label, selected = option.isSelected) {
                        onSelect(option)
                        onDismiss()
                    }
                }
                if (options.isEmpty() && !allowNone) {
                    Text("No hay pistas disponibles")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
private fun TrackRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, modifier = Modifier.padding(start = 4.dp))
    }
}
