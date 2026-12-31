package com.example.xtreamplayer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.xtreamplayer.cinema.CinemaColors
import com.example.xtreamplayer.cinema.CinemaNavGraph
import com.example.xtreamplayer.cinema.CinemaTheme
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.repository.XtreamRepository

/** v5 "cinema" skin. Like v2/v3/v4, it has its own fixed look and ignores the accent-theme setting. */
@Composable
fun SkinRoot(settings: AppSettingsState, repository: XtreamRepository) {
    CinemaTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = CinemaColors.BgDeep) {
            CinemaNavGraph(repository = repository)
        }
    }
}
