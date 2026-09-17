package com.example.xtreamplayer.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A small floating in-app preview that survives navigating away from the
 * full player, as an alternative to system Picture-in-Picture — some TV
 * boxes/projectors don't support PiP reliably (or at all), while this is
 * just a Compose overlay that works everywhere. Backed by mutableStateOf
 * (unlike ZapState/AutoplayState) because it's observed reactively at the
 * app root to decide whether to render the overlay, not just read once at
 * an event-handler call site.
 */
object MiniPlayerState {
    var isActive: Boolean by mutableStateOf(false)
        private set
    var title: String by mutableStateOf("")
        private set
    var url: String by mutableStateOf("")
        private set

    fun activate(title: String, url: String) {
        this.title = title
        this.url = url
        isActive = true
    }

    fun clear() {
        isActive = false
        title = ""
        url = ""
    }
}
