package com.example.xtreamplayer.ui.player

import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player

/**
 * "The user just pressed something" signal for the player's auto-hiding
 * controls. Fed from Activity.onUserInteraction, which sees every remote
 * key and touch no matter which view or Compose node has focus — unlike
 * PlayerView's own controller timer, which never hears keys that land on
 * our Compose back/settings buttons (so on TV it could leave them stuck on
 * screen).
 */
object PlayerInteraction {
    var tick by mutableIntStateOf(0)
        private set

    fun onUserInteraction() {
        tick++
    }
}

/**
 * Keeps the display awake while this view's player is actually playing, so
 * TVs and phones don't start their screensaver / dim mid-movie. Released
 * as soon as playback pauses or stops, like any video app.
 */
fun View.keepScreenOnWhilePlaying(player: Player) {
    keepScreenOn = player.isPlaying
    player.addListener(object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            keepScreenOn = isPlaying
        }
    })
}
