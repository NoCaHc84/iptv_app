package com.example.xtreamplayer.ui.player

/**
 * Tiny cross-cutting flag so MainActivity's onUserLeaveHint (an imperative
 * Activity callback, outside Compose) knows whether a video is currently
 * playing and whether the user has PiP enabled, without plumbing a
 * ViewModel through the whole nav graph just for this.
 */
object PipState {
    var isPlaybackActive: Boolean = false
    var pipEnabled: Boolean = true
}
