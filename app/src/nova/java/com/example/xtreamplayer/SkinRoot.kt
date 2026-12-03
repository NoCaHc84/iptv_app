package com.example.xtreamplayer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.nova.NovaColors
import com.example.xtreamplayer.nova.NovaNavGraph
import com.example.xtreamplayer.nova.NovaTheme

/** v4 "nova" skin. Like v2/v3, it has its own fixed look and ignores the accent-theme setting. */
@Composable
fun SkinRoot(settings: AppSettingsState, repository: XtreamRepository) {
    NovaTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = NovaColors.BgDeep) {
            NovaNavGraph(repository = repository)
        }
    }
}
