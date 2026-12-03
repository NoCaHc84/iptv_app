package com.example.xtreamplayer.nova

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.xtreamplayer.ui.common.tvFocusableClickable

/**
 * Narrow icon-only left rail for the utility actions the screenshot this
 * skin is modeled after keeps outside the Live TV/Movies/Series switcher —
 * favorites, global search and settings. "Multiscreen", "Sports Hub" and
 * "Recordings" from that reference aren't features this app has, so they're
 * left out rather than faked.
 */
@Composable
fun NovaUtilityRail(
    favoritesSelected: Boolean,
    onFavorites: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(64.dp)
            .background(NovaColors.BgDeep)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        NovaRailButton(Icons.Filled.Star, "Favoritos", selected = favoritesSelected, onClick = onFavorites)
        NovaRailButton(Icons.Filled.Search, "Buscar", onClick = onSearch)
        Spacer(Modifier.weight(1f))
        NovaRailButton(Icons.Filled.Settings, "Ajustes", onClick = onSettings)
        NovaRailButton(Icons.AutoMirrored.Filled.Logout, "Cerrar sesión", onClick = onLogout)
    }
}

@Composable
private fun NovaRailButton(icon: ImageVector, description: String, selected: Boolean = false, onClick: () -> Unit) {
    Icon(
        icon,
        contentDescription = description,
        tint = if (selected) NovaColors.Accent else NovaColors.TextMuted,
        modifier = Modifier
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) NovaColors.PanelHigh else androidx.compose.ui.graphics.Color.Transparent)
            .tvFocusableClickable(shape = RoundedCornerShape(12.dp), onClick = onClick)
            .padding(10.dp)
            .size(22.dp)
    )
}
