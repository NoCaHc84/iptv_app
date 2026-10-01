package com.example.xtreamplayer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.navigation.XtreamNavGraph
import com.example.xtreamplayer.ui.theme.XtreamPlayerTheme

/** v1 "classic" skin: the original NXP interface. */
@Composable
fun SkinRoot(settings: AppSettingsState, repository: XtreamRepository) {
    XtreamPlayerTheme(theme = settings.theme) {
        Surface(modifier = Modifier.fillMaxSize()) {
            XtreamNavGraph(repository = repository)
        }
    }
}
