package com.example.xtreamplayer.ui.player

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.xtreamplayer.BuildConfig
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.local.LiveStreamFormat
import com.example.xtreamplayer.data.local.WatchType
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.common.tvFocusableClickable
import kotlinx.coroutines.launch
import java.util.Locale

/** Network hiccups on IPTV streams are common and usually transient — keep
 *  reconnecting (with growing pauses, see PlaybackTuning.backoffMs) before
 *  giving up and showing the error screen. Live gets more attempts (~1.5 min
 *  total) since a channel blip is the most common case; VOD resumes at the
 *  same position on every attempt. */
private const val MAX_LIVE_RETRIES = 12

/** Player controls disappear after this long without any remote key / touch. */
private const val CONTROLS_HIDE_DELAY_MS = 5_000L
private const val MAX_VOD_RETRIES = 6

/** How often playback position is checkpointed to disk for "resume playback". Also used by [VlcPlayerScreen]. */
internal const val WATCH_PROGRESS_SAVE_INTERVAL_MS = 10_000L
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

/** Also used by [VlcPlayerScreen] — same URL shapes regardless of playback engine. */
internal fun parseWatchKey(url: String): Pair<WatchType, String>? {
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
    // Media3/ExoPlayer itself only supports API 23+ (see the minSdk comment
    // in build.gradle.kts) — everything below this point in this function
    // constructs ExoPlayer objects, so older devices are routed to the
    // separate libVLC-based screen instead of ever reaching that code.
    if (Build.VERSION.SDK_INT < 23) {
        VlcPlayerScreen(title, streamUrl, repository, onBack)
        return
    }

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
    // Whether the current URL has reached READY at least once (a failure
    // before that is "won't start", after that it's "dropped").
    var startedCurrent by remember(currentUrl) { mutableStateOf(false) }
    var formatFallbackTried by remember { mutableStateOf(false) }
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
        PlaybackTuning.create(context, trackSelector)
            .apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(streamUrl)))
                playWhenReady = true
                prepare()
            }
    }

    /** Re-opens the current stream: live jumps back to "now", VOD keeps its position. */
    fun reload() {
        errorMessage = null
        val item = MediaItem.fromUri(Uri.parse(currentUrl))
        if (PlaybackTuning.isLiveUrl(currentUrl)) exoPlayer.setMediaItem(item) else exoPlayer.setMediaItem(item, exoPlayer.currentPosition)
        exoPlayer.playWhenReady = true
        exoPlayer.prepare()
    }

    /** Shared by real errors and the stall watchdog. */
    fun handleFailure(message: String?) {
        // Live channel that never started on HLS: try the same channel as
        // MPEG-TS once before anything else (only in the AUTO format mode).
        val tsUrl = PlaybackTuning.liveHlsToTs(currentUrl)
        if (!startedCurrent && !formatFallbackTried && tsUrl != null && repository.liveStreamFormat == LiveStreamFormat.AUTO) {
            formatFallbackTried = true
            currentUrl = tsUrl
            reload()
            return
        }
        val maxRetries = if (PlaybackTuning.isLiveUrl(currentUrl)) MAX_LIVE_RETRIES else MAX_VOD_RETRIES
        if (retryCount < maxRetries) {
            retryCount++
            val attempt = retryCount
            scope.launch {
                kotlinx.coroutines.delay(PlaybackTuning.backoffMs(attempt))
                if (retryCount == attempt) reload()
            }
        } else {
            errorMessage = message ?: "No se pudo reproducir el contenido"
        }
    }

    fun playUrl(newTitle: String, newUrl: String) {
        currentTitle = newTitle
        currentUrl = newUrl
        tracks = Tracks.EMPTY
        errorMessage = null
        retryCount = 0
        formatFallbackTried = false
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
                    startedCurrent = true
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
                // Live HLS that fell too far behind: just jump back to "now".
                if (error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                    return
                }
                handleFailure(error.message)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Stall watchdog: a stream can sit in BUFFERING forever without ever
    // raising an error (panel stopped sending but kept the socket open, or
    // a dead HLS playlist). Past the timeout, treat it as a failure so the
    // normal reconnect path kicks in instead of a spinner that never ends.
    LaunchedEffect(isBuffering, currentUrl, retryCount) {
        if (!isBuffering || errorMessage != null) return@LaunchedEffect
        kotlinx.coroutines.delay(if (startedCurrent) PlaybackTuning.STALL_TIMEOUT_MS else PlaybackTuning.FIRST_START_TIMEOUT_MS)
        if (isBuffering && exoPlayer.playWhenReady && errorMessage == null) {
            handleFailure("La transmisión dejó de responder")
        }
    }

    // Frozen-frame watchdog: a corrupt/dropped TS packet can leave the
    // decoder stuck on the same frame while ExoPlayer still reports
    // STATE_READY/isPlaying, so the buffering-based watchdog above never
    // fires — this instead polls whether playback position is actually
    // advancing, independent of playbackState.
    LaunchedEffect(exoPlayer) {
        var lastPosition = -1L
        var stuckSinceMs = -1L
        while (true) {
            kotlinx.coroutines.delay(PlaybackTuning.FROZEN_FRAME_POLL_INTERVAL_MS)
            if (exoPlayer.isPlaying && errorMessage == null) {
                val position = exoPlayer.currentPosition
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

    // Auto-hiding controls (back/settings buttons + the native progress
    // bar): any remote key or touch shows them, and they fade out after
    // CONTROLS_HIDE_DELAY_MS of no input while playing. Paused/ended keeps
    // them up, and so does any open menu or dialog.
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    val interactionTick = PlayerInteraction.tick
    val anyMenuOpen = showSettingsMenu || showAudioPicker || showSubtitlePicker || showResizeModePicker
    LaunchedEffect(interactionTick) {
        if (interactionTick > 0) playerViewRef?.showController()
    }
    // Crossing D-pad focus from the native PlayerView into these overlaid
    // Compose icons via Android's own focus-finder is unreliable — it mostly
    // works with the device's own remote but routinely fails with keys
    // relayed through HDMI-CEC from the TV's remote (different dispatch
    // path/timing). Forcing focus onto the settings icon the moment the
    // controls appear means reaching it never depends on that jump working.
    val settingsFocusRequester = remember { FocusRequester() }
    LaunchedEffect(controlsVisible) {
        if (controlsVisible) runCatching { settingsFocusRequester.requestFocus() }
    }
    LaunchedEffect(interactionTick, controlsVisible, anyMenuOpen, isBuffering) {
        if (!controlsVisible || anyMenuOpen) return@LaunchedEffect
        kotlinx.coroutines.delay(CONTROLS_HIDE_DELAY_MS)
        if (exoPlayer.isPlaying) {
            playerViewRef?.hideController()
            // Hand D-pad focus back to the video so the next OK/arrow press
            // just brings the controls back, instead of landing on a hidden button.
            playerViewRef?.requestFocus()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    player = exoPlayer
                    useController = true
                    controllerShowTimeoutMs = CONTROLS_HIDE_DELAY_MS.toInt()
                    controllerHideOnTouch = true
                    isFocusable = true
                    keepScreenOnWhilePlaying(exoPlayer)
                    playerViewRef = this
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
            Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                if (retryCount > 0) {
                    Text(
                        "Reconectando… (intento $retryCount)",
                        color = Color.White,
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        errorMessage?.let {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = "$currentTitle: $it", color = Color.White)
                Button(
                    onClick = { retryCount = 0; reload() },
                    modifier = Modifier.padding(top = 12.dp)
                ) { Text("Reintentar") }
            }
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
                // Icon + tvFocusableClickable (not IconButton) so a D-pad-focused
                // button over the video is actually visible — IconButton's
                // default ripple indication doesn't show up reliably there,
                // which read as "the remote can't reach this button" before.
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    tint = Color.White,
                    modifier = Modifier.tvFocusableClickable(onClick = handleBack).padding(12.dp)
                )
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
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = "Ajustes del reproductor",
                    tint = Color.White,
                    modifier = Modifier
                        .focusRequester(settingsFocusRequester)
                        .tvFocusableClickable(onClick = { showSettingsMenu = true })
                        .padding(12.dp)
                )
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
            .tvFocusableClickable(onClick = onClick)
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

/** Also reused by [VlcPlayerScreen]'s audio-track picker — signature is engine-agnostic. */
@Composable
internal fun TrackRow(label: String, selected: Boolean, onClick: () -> Unit) {
    // The RadioButton's own onClick is left null so the Row (via
    // tvFocusableClickable) is the only D-pad focus stop per line — having
    // both focusable made the remote's focus order skip around the dialog
    // instead of moving row by row.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusableClickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 4.dp))
    }
}
