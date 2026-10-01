package com.example.xtreamplayer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.smarters.SmartersColors
import com.example.xtreamplayer.smarters.SmartersNavGraph
import com.example.xtreamplayer.smarters.SmartersTheme

/** v3 "smarters" skin. Like v2, it has its own fixed look and ignores the accent-theme setting. */
@Composable
fun SkinRoot(settings: AppSettingsState, repository: XtreamRepository) {
    SmartersTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = SmartersColors.BgStart) {
            SmartersNavGraph(repository = repository)
        }
    }
}
