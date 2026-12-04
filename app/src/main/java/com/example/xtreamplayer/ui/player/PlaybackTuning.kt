package com.example.xtreamplayer.ui.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import com.example.xtreamplayer.data.remote.NetworkModule
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory

/**
 * One place for how every player in the app (full screen, live preview,
 * mini-player — in every skin) is built, tuned for IPTV panels that
 * routinely hiccup:
 *
 * - bigger forward buffer, so a short network dip doesn't reach the screen;
 * - quick start (1.5 s buffered is enough to begin);
 * - more chunk/segment retries inside ExoPlayer before it surfaces an error;
 * - MPEG-TS extractor flags that let live .ts streams start on non-IDR
 *   keyframes instead of sitting black until the next IDR;
 * - decoder fallback, for TV boxes whose primary hardware decoder refuses
 *   a stream (black screen otherwise);
 * - FFmpeg software decoders (NextRenderersFactory, EXTENSION_RENDERER_MODE_PREFER)
 *   ahead of platform ones: a lot of Xtream panels send AC3/EAC3 audio, and
 *   plenty of devices either have no hardware decoder for it or only a
 *   passthrough-only one that reports as working but outputs silence
 *   without an HDMI AV receiver attached — video plays, no sound, no error.
 *   Preferring the FFmpeg path sidesteps that instead of hoping the
 *   platform decoder it finds actually produces audio.
 *
 * The stalled-connection side (a panel that stops sending without closing
 * the socket) is handled by the media OkHttp client's read timeout in
 * [NetworkModule], which turns a silent hang into an error we can retry.
 */
@OptIn(UnstableApi::class)
object PlaybackTuning {

    /** Retries ExoPlayer does per chunk/segment on its own before reporting an error. */
    private const val LOADER_RETRIES = 6

    fun create(
        context: Context,
        trackSelector: DefaultTrackSelector? = null,
        lightweight: Boolean = false
    ): ExoPlayer {
        // Previews and the mini-player keep a smaller buffer: they're
        // glanced at, and several can exist on low-memory TV boxes.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ if (lightweight) 15_000 else 30_000,
                /* maxBufferMs = */ if (lightweight) 30_000 else 90_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ if (lightweight) 3_000 else 5_000
            )
            .build()

        val extractors = DefaultExtractorsFactory()
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
            )

        val mediaSourceFactory = DefaultMediaSourceFactory(OkHttpDataSource.Factory(NetworkModule.mediaOkHttpClient), extractors)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(LOADER_RETRIES))

        val renderers = NextRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)

        return ExoPlayer.Builder(context, renderers)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .apply { if (trackSelector != null) setTrackSelector(trackSelector) }
            .build()
    }

    fun isLiveUrl(url: String): Boolean = url.contains("/live/")

    /** `.../live/u/p/123.m3u8` → `.../live/u/p/123.ts` (null if it isn't a live HLS URL). */
    fun liveHlsToTs(url: String): String? =
        if (isLiveUrl(url) && url.endsWith(".m3u8")) url.removeSuffix(".m3u8") + ".ts" else null

    /** Exponential backoff: 1 s, 2 s, 4 s, then 8 s per attempt. */
    fun backoffMs(attempt: Int): Long = (1_000L shl (attempt - 1).coerceIn(0, 3))

    /**
     * Self-healing for the small players that have no error UI of their own
     * (live preview, mini-player): live streams that fall behind the live
     * window jump back to "now", and any other error re-opens the stream
     * with backoff, forever while the player exists. Also re-opens a stream
     * stuck buffering for too long. Returns a function that detaches it.
     */
    fun attachAutoRecover(player: ExoPlayer, url: String): () -> Unit {
        val handler = Handler(Looper.getMainLooper())
        val live = isLiveUrl(url)
        var attempt = 0
        val reload = Runnable {
            if (live) {
                player.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
            } else {
                player.setMediaItem(MediaItem.fromUri(Uri.parse(url)), player.currentPosition)
            }
            player.prepare()
            player.playWhenReady = true
        }
        val stallCheck = Runnable {
            if (player.playbackState == Player.STATE_BUFFERING && player.playWhenReady) reload.run()
        }
        // Frozen-frame watchdog: polls whether playback position is
        // actually advancing, independent of playbackState (see
        // FROZEN_FRAME_TIMEOUT_MS for why STATE-based detection misses this).
        var lastPosition = -1L
        var stuckSinceMs = -1L
        val frozenFrameCheck = object : Runnable {
            override fun run() {
                if (player.isPlaying) {
                    val position = player.currentPosition
                    if (position == lastPosition) {
                        if (stuckSinceMs == -1L) {
                            stuckSinceMs = android.os.SystemClock.uptimeMillis()
                        } else if (android.os.SystemClock.uptimeMillis() - stuckSinceMs >= FROZEN_FRAME_TIMEOUT_MS) {
                            stuckSinceMs = -1L
                            lastPosition = -1L
                            reload.run()
                        }
                    } else {
                        stuckSinceMs = -1L
                    }
                    lastPosition = position
                } else {
                    lastPosition = -1L
                    stuckSinceMs = -1L
                }
                handler.postDelayed(this, FROZEN_FRAME_POLL_INTERVAL_MS)
            }
        }
        handler.post(frozenFrameCheck)
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    player.seekToDefaultPosition()
                    player.prepare()
                    return
                }
                attempt++
                handler.removeCallbacks(reload)
                handler.postDelayed(reload, backoffMs(attempt))
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                handler.removeCallbacks(stallCheck)
                when (playbackState) {
                    Player.STATE_READY -> attempt = 0
                    Player.STATE_BUFFERING -> handler.postDelayed(stallCheck, STALL_TIMEOUT_MS)
                    else -> Unit
                }
            }
        }
        player.addListener(listener)
        return {
            player.removeListener(listener)
            handler.removeCallbacksAndMessages(null)
        }
    }

    /** Buffering longer than this (with the user wanting playback) counts as a stall. */
    const val STALL_TIMEOUT_MS = 12_000L

    /** Poll interval for the frozen-frame watchdog (see [attachAutoRecover] and PlayerScreen). */
    const val FROZEN_FRAME_POLL_INTERVAL_MS = 2_000L

    /**
     * A corrupt/dropped TS packet can leave the decoder stuck on the same
     * frame while ExoPlayer still reports STATE_READY/isPlaying — the
     * buffering-based stall watchdog never sees that, since playbackState
     * never changes, so playback position itself has to be polled instead.
     * Position frozen this long while supposedly playing counts as a stall.
     */
    const val FROZEN_FRAME_TIMEOUT_MS = 8_000L

    /** First start of a stream gets more slack: slow panels can take a while to answer. */
    const val FIRST_START_TIMEOUT_MS = 20_000L
}
