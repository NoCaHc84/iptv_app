package com.example.xtreamplayer

import android.app.PictureInPictureParams
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xtreamplayer.ui.common.DemoExpiredScreen
import com.example.xtreamplayer.ui.common.DemoTrial
import com.example.xtreamplayer.ui.common.DemoWatermark
import com.example.xtreamplayer.ui.common.LocalizedContent
import com.example.xtreamplayer.ui.common.PinGraceState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.formatDemoRemaining
import com.example.xtreamplayer.ui.player.MiniPlayerState
import com.example.xtreamplayer.ui.player.PipState
import com.example.xtreamplayer.ui.player.PlayerInteraction
import com.example.xtreamplayer.ui.settings.SettingsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as XtreamApp
        val repository = app.repository
        if (DemoTrial.isEnabled) startDemoClock()
        setContent {
            if (DemoTrial.isEnabled && DemoTrial.expired) {
                // Swapping out the whole tree also disposes the player (and its stream).
                LaunchedEffect(Unit) {
                    repository.logout()
                    PinGraceState.clear()
                    MiniPlayerState.clear()
                }
                DemoExpiredScreen()
                return@setContent
            }

            val settingsViewModel: SettingsViewModel = viewModel(
                factory = ViewModelFactory { SettingsViewModel(app.settingsRepository, repository, applicationContext) }
            )
            val settings by settingsViewModel.settings.collectAsState()
            LaunchedEffect(settings.pipEnabled) { PipState.pipEnabled = settings.pipEnabled }
            LaunchedEffect(settings.liveStreamFormat) { repository.liveStreamFormat = settings.liveStreamFormat }

            Box(Modifier.fillMaxSize()) {
                LocalizedContent(settings.language) {
                    // Provided per "skin" flavor: classic (v1) or kodi (v2).
                    SkinRoot(settings = settings, repository = repository)
                }
                if (BuildConfig.IS_DEMO_BUILD) {
                    DemoWatermark(remaining = if (DemoTrial.isEnabled) formatDemoRemaining(DemoTrial.remainingMs) else null)
                }
            }
        }
    }

    /** Counts demo usage while the activity is visible (STARTED covers PiP too). */
    private fun startDemoClock() {
        DemoTrial.init(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                var last = SystemClock.elapsedRealtime()
                try {
                    while (!DemoTrial.expired) {
                        delay(1_000)
                        val now = SystemClock.elapsedRealtime()
                        DemoTrial.addUsage(now - last)
                        last = now
                    }
                } finally {
                    DemoTrial.flush()
                }
            }
        }
    }

    /** Every key/touch, wherever focus is — drives the player's auto-hiding controls. */
    override fun onUserInteraction() {
        super.onUserInteraction()
        PlayerInteraction.onUserInteraction()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && PipState.isPlaybackActive && PipState.pipEnabled) {
            runCatching {
                enterPictureInPictureMode(PictureInPictureParams.Builder().build())
            }
        }
    }
}
