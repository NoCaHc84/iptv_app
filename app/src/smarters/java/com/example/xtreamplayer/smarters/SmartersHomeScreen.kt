package com.example.xtreamplayer.smarters

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xtreamplayer.data.model.UserInfo
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.PinGraceState
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.MiniPlayerState
import com.example.xtreamplayer.ui.player.ZapState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SmartersDestination { LIVE, MOVIES, SERIES, GUIDE, SEARCH, SETTINGS, CONTINUE }

@Composable
fun SmartersHomeScreen(
    repository: XtreamRepository,
    onNavigate: (SmartersDestination) -> Unit,
    onLoggedOut: () -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current as? Activity
    val compact = isSmartersCompact()
    val liveRequester = remember { FocusRequester() }
    var confirmLogout by remember { mutableStateOf(false) }
    val userInfo by produceState<UserInfo?>(null) { value = repository.getAccountInfo().getOrNull()?.userInfo }
    val progress by repository.watchProgressFlow().collectAsState(initial = emptyList())
    val continueCount = progress.count { it.isResumable() }

    LaunchedEffect(Unit) { runCatching { liveRequester.requestFocus() } }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Cerrar sesión") },
            text = { Text("¿Querés cerrar la sesión de este usuario?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    scope.launch {
                        repository.logout()
                        PinGraceState.clear()
                        MiniPlayerState.clear()
                        onLoggedOut()
                    }
                }) { Text("Cerrar sesión") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false; activity?.moveTaskToBack(true) }) { Text("Salir de la app") }
            }
        )
    }

    SmartersBackground {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp)) {
            // Top bar: logo · clock · actions
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SmartersLogo()
                Spacer(Modifier.weight(1f))
                if (!compact) {
                    SmartersClock(alignEnd = false)
                    Spacer(Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmartersIconButton(Icons.Filled.Search, "Buscar") { onNavigate(SmartersDestination.SEARCH) }
                    SmartersIconButton(Icons.Filled.Settings, "Ajustes") { onNavigate(SmartersDestination.SETTINGS) }
                    SmartersIconButton(Icons.AutoMirrored.Filled.Logout, "Cerrar sesión") { confirmLogout = true }
                }
            }
            Spacer(Modifier.height(18.dp))

            if (compact) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BigTile("TV en vivo", Icons.Filled.LiveTv, SmartersColors.LiveGradient, Modifier.fillMaxWidth().height(150.dp), liveRequester) {
                        onNavigate(SmartersDestination.LIVE)
                    }
                    BigTile("Películas", Icons.Filled.Movie, SmartersColors.MoviesGradient, Modifier.fillMaxWidth().height(130.dp)) {
                        onNavigate(SmartersDestination.MOVIES)
                    }
                    BigTile("Series", Icons.Filled.VideoLibrary, SmartersColors.SeriesGradient, Modifier.fillMaxWidth().height(130.dp)) {
                        onNavigate(SmartersDestination.SERIES)
                    }
                    SmallTile("Guía TV (EPG)", Icons.Filled.CalendarViewWeek, Modifier.fillMaxWidth()) { onNavigate(SmartersDestination.GUIDE) }
                    SmallTile("Continuar viendo", Icons.Filled.PlayCircle, Modifier.fillMaxWidth()) { onNavigate(SmartersDestination.CONTINUE) }
                }
            } else {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    BigTile("TV en vivo", Icons.Filled.LiveTv, SmartersColors.LiveGradient, Modifier.weight(1.25f).fillMaxHeight(), liveRequester, iconSize = 96.dp) {
                        onNavigate(SmartersDestination.LIVE)
                    }
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        BigTile("Películas", Icons.Filled.Movie, SmartersColors.MoviesGradient, Modifier.weight(1f).fillMaxWidth()) {
                            onNavigate(SmartersDestination.MOVIES)
                        }
                        BigTile("Series", Icons.Filled.VideoLibrary, SmartersColors.SeriesGradient, Modifier.weight(1f).fillMaxWidth()) {
                            onNavigate(SmartersDestination.SERIES)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    SmallTile("Guía TV (EPG)", Icons.Filled.CalendarViewWeek, Modifier.weight(1f)) { onNavigate(SmartersDestination.GUIDE) }
                    SmallTile(
                        "Continuar viendo" + if (continueCount > 0) " ($continueCount)" else "",
                        Icons.Filled.PlayCircle,
                        Modifier.weight(1f)
                    ) { onNavigate(SmartersDestination.CONTINUE) }
                    SmallTile("Buscar", Icons.Filled.Search, Modifier.weight(1f)) { onNavigate(SmartersDestination.SEARCH) }
                }
            }

            // Footer: account expiry + user, as on the Smarters dashboard.
            Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text(
                    "Vencimiento: ${if (userInfo == null) "—" else formatExpiry(userInfo?.expDate)}",
                    color = SmartersColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "Usuario: ${userInfo?.username ?: repository.activeSession?.username.orEmpty()}",
                    color = SmartersColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

private fun formatExpiry(raw: String?): String {
    val seconds = raw?.toLongOrNull() ?: return "Ilimitado"
    return SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(seconds * 1000))
}

@Composable
private fun BigTile(
    label: String,
    icon: ImageVector,
    gradient: List<Color>,
    modifier: Modifier,
    focusRequester: FocusRequester? = null,
    iconSize: Dp = 64.dp,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .smartersFocusable(shape = shape, zoom = 1.03f, onClick = onClick)
            .background(Brush.linearGradient(gradient), shape)
            .padding(22.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.95f), modifier = Modifier.align(Alignment.Center).size(iconSize))
        Text(
            label.uppercase(),
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 22.sp,
            letterSpacing = 1.5.sp,
            modifier = Modifier.align(Alignment.BottomStart)
        )
    }
}

@Composable
private fun SmallTile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .smartersFocusable(shape = shape, zoom = 1.04f, onClick = onClick)
            .background(SmartersColors.PanelHigh.copy(alpha = 0.85f), shape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = SmartersColors.Accent, modifier = Modifier.size(26.dp))
        Text(label.uppercase(), color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}
