package com.example.xtreamplayer.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.xtreamplayer.ui.common.tvFocusableClickable

enum class CinemaTab(val label: String) {
    HOME("Inicio"), LIVE("En vivo"), MOVIES("Películas"), SERIES("Series")
}

/**
 * Single always-on-top bar: logo + section tabs on the left, utility
 * icons (favorites/search/settings/logout) on the right — unlike v4's
 * separate top bar + left rail, this skin keeps everything in one row to
 * match the warm/gold "cinema" look this is modeled on.
 */
@Composable
fun CinemaTopBar(
    selectedTab: CinemaTab,
    onSelectTab: (CinemaTab) -> Unit,
    favoritesSelected: Boolean,
    onFavorites: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(CinemaColors.Panel)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.LocalMovies, contentDescription = null, tint = CinemaColors.Accent, modifier = Modifier.size(22.dp))
            Text(
                "XTREAM",
                style = MaterialTheme.typography.titleMedium,
                color = CinemaColors.Accent,
                modifier = Modifier.padding(start = 8.dp, end = 28.dp)
            )
            CinemaTab.entries.forEach { tab ->
                CinemaTabChip(tab = tab, selected = tab == selectedTab, onClick = { onSelectTab(tab) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            CinemaIconButton(Icons.Filled.Star, "Favoritos", selected = favoritesSelected, onClick = onFavorites)
            CinemaIconButton(Icons.Filled.Search, "Buscar", onClick = onSearch)
            CinemaIconButton(Icons.Filled.Settings, "Ajustes", onClick = onSettings)
            CinemaIconButton(Icons.AutoMirrored.Filled.Logout, "Cerrar sesión", onClick = onLogout)
        }
    }
}

@Composable
private fun CinemaTabChip(tab: CinemaTab, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(end = 10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) CinemaColors.AccentDim else Color.Transparent)
            .tvFocusableClickable(shape = RoundedCornerShape(999.dp), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            tab.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.Black else CinemaColors.TextMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun CinemaIconButton(icon: ImageVector, description: String, selected: Boolean = false, onClick: () -> Unit) {
    Icon(
        icon,
        contentDescription = description,
        tint = if (selected) CinemaColors.Accent else CinemaColors.TextMuted,
        modifier = Modifier
            .padding(start = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) CinemaColors.PanelHigh else Color.Transparent)
            .tvFocusableClickable(shape = RoundedCornerShape(10.dp), onClick = onClick)
            .padding(8.dp)
            .size(22.dp)
    )
}
