package com.example.xtreamplayer

import android.app.PictureInPictureParams
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xtreamplayer.ui.common.LocalizedContent
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.navigation.XtreamNavGraph
import com.example.xtreamplayer.ui.player.PipState
import com.example.xtreamplayer.ui.settings.SettingsViewModel
import com.example.xtreamplayer.ui.theme.XtreamPlayerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as XtreamApp
        val repository = app.repository
        setContent {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = ViewModelFactory { SettingsViewModel(app.settingsRepository, repository, applicationContext) }
            )
            val settings by settingsViewModel.settings.collectAsState()
            LaunchedEffect(settings.pipEnabled) { PipState.pipEnabled = settings.pipEnabled }

            LocalizedContent(settings.language) {
                XtreamPlayerTheme(theme = settings.theme) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        XtreamNavGraph(repository = repository)
                    }
                }
            }
        }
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
