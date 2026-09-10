package com.example.xtreamplayer.ui.player

data class AutoplayEpisode(val title: String, val url: String)

/**
 * Cross-cutting "what's the full episode order, and where am I" for
 * autoplay-next-episode — same pattern as [ZapState]. Populated by
 * SeriesScreen/SeriesQuickViewScreen right before launching playback (the
 * full flattened episode list across all seasons + which one was tapped);
 * every other screen that can start playback clears it on composition so a
 * stale series chain can never leak into a live channel or movie and
 * auto-advance into the wrong thing when playback ends.
 */
object AutoplayState {
    var episodes: List<AutoplayEpisode> = emptyList()
    var currentIndex: Int = -1

    fun clear() {
        episodes = emptyList()
        currentIndex = -1
    }

    fun hasNext(): Boolean = currentIndex in episodes.indices && currentIndex + 1 < episodes.size

    /** Advances to and returns the next episode, or null if there isn't one. */
    fun advance(): AutoplayEpisode? {
        if (!hasNext()) return null
        currentIndex++
        return episodes[currentIndex]
    }
}
