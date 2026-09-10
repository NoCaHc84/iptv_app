package com.example.xtreamplayer.ui.player

data class ZapChannel(val title: String, val url: String)

/**
 * Cross-cutting "what channel list am I in, and where" for swipe-to-zap.
 * Populated by LiveScreen right before it launches playback (with the full
 * category's channel list + which one was tapped); every other screen that
 * can start playback (VOD, series, dashboard, guide) clears it on
 * composition so a stale live-TV channel list can never leak into a movie
 * player and make swiping do something unexpected there.
 */
object ZapState {
    var channels: List<ZapChannel> = emptyList()
    var currentIndex: Int = -1

    fun clear() {
        channels = emptyList()
        currentIndex = -1
    }
}
