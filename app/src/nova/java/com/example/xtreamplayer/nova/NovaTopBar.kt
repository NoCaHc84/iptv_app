package com.example.xtreamplayer.nova

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.xtreamplayer.ui.common.tvFocusableClickable
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NovaTab(val label: String) { LIVE("Live TV"), MOVIES("Movies"), SERIES("Series") }

/**
 * Slim always-on-top header: a live clock/date on the left (purely
 * decorative — the screenshot this skin is modeled after has one), the app
 * mark, the Live TV/Movies/Series switcher, and a plan badge on the right.
 * Each content area below keeps its own existing header (category name,
 * search, refresh), so this bar only owns section switching, not browsing.
 */
@Composable
fun NovaTopBar(
    selectedTab: NovaTab,
    onSelectTab: (NovaTab) -> Unit,
    isDemo: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(NovaColors.Panel)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        NovaClock(modifier = Modifier.weight(1f))

        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(Icons.Filled.LiveTv, contentDescription = null, tint = NovaColors.Accent)
            Text(
                "NXP 4",
                style = MaterialTheme.typography.titleMedium,
                color = NovaColors.Text,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Row(
            modifier = Modifier.weight(1f).padding(start = 24.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            NovaTab.entries.forEach { tab ->
                NovaTabChip(tab = tab, selected = tab == selectedTab, onClick = { onSelectTab(tab) })
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (isDemo) NovaColors.PanelHigh else NovaColors.AccentDim)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                if (isDemo) "Demo" else "Pro",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}

@Composable
private fun NovaTabChip(tab: NovaTab, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) NovaColors.AccentDim else Color.Transparent)
            .tvFocusableClickable(shape = RoundedCornerShape(999.dp), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            tab.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else NovaColors.TextMuted
        )
    }
}

@Composable
private fun NovaClock(modifier: Modifier = Modifier) {
    var now by remember { mutableStateOf(Date()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1_000)
        }
    }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()) }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(timeFormat.format(now), style = MaterialTheme.typography.titleMedium, color = NovaColors.Text)
        Text(
            dateFormat.format(now),
            style = MaterialTheme.typography.bodySmall,
            color = NovaColors.TextMuted,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}
