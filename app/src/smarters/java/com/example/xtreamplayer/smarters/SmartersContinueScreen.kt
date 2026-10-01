package com.example.xtreamplayer.smarters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.xtreamplayer.data.local.WatchType
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState
import kotlinx.coroutines.launch

/** Movies and episodes left halfway. OK resumes; long press / MENU removes from the list. */
@Composable
fun SmartersContinueScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val all by repository.watchProgressFlow().collectAsState(initial = emptyList())
    val items = all.filter { it.isResumable() }.sortedByDescending { it.updatedAt }
    val gatedPlay = rememberGatedPlay(onPlay)
    val scope = rememberCoroutineScope()

    SmartersBackground {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            SmartersTopBar("Continuar viendo", onBack = onBack)
            if (items.isEmpty()) {
                SmartersEmpty("No hay nada a medio ver todavía.")
                return@Column
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(items) { p ->
                    SmartersPoster(
                        title = p.title + "  ·  " + formatPosition(p.positionMs),
                        imageUrl = repository.streamIconUrl(p.iconPath),
                        progress = p.positionMs.toFloat() / p.durationMs,
                        onLongClick = { scope.launch { repository.clearWatchProgress(p.type, p.id) } },
                        onClick = {
                            val url = when (p.type) {
                                WatchType.VOD -> repository.vodStreamUrl(p.id, p.extension ?: "mp4")
                                WatchType.EPISODE -> repository.seriesEpisodeUrl(p.id, p.extension ?: "mp4")
                            }
                            gatedPlay(p.categoryId, p.title, url)
                        }
                    )
                }
            }
        }
    }
}
