package com.example.xtreamplayer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.kodi.KodiColors
import com.example.xtreamplayer.kodi.KodiNavGraph
import com.example.xtreamplayer.kodi.KodiTheme

/** v2 "kodi" skin. The accent-theme setting is ignored here: v2 always looks like Kodi. */
@Composable
fun SkinRoot(settings: AppSettingsState, repository: XtreamRepository) {
    KodiTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = KodiColors.BgBottom) {
            KodiNavGraph(repository = repository)
        }
    }
}
