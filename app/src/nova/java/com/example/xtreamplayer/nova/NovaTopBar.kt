package com.example.xtreamplayer.nova

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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

/** Below this width the Live TV/Movies/Series switcher gets its own full-width row instead of squeezing in next to the clock and badge. */
private val WIDE_TOPBAR_THRESHOLD = 600.dp

/**
 * Slim always-on-top header: a live clock/date (purely decorative — the
 * screenshot this skin is modeled after has one), the app mark, the Live
 * TV/Movies/Series switcher, and a plan badge. Each content area below
 * keeps its own existing header (category name, search, refresh), so this
 * bar only owns section switching, not browsing.
 *
 * On a phone-width screen the three tabs don't have room to share one row
 * with the clock and badge without being squeezed down to nothing, so they
 * drop to their own full-width row underneath instead.
 */
@Composable
fun NovaTopBar(
    selectedTab: NovaTab,
    onSelectTab: (NovaTab) -> Unit,
    isDemo: Boolean,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier.fillMaxWidth().background(NovaColors.Panel)) {
        val isWide = maxWidth >= WIDE_TOPBAR_THRESHOLD
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                NovaLogo(showClock = true, modifier = Modifier.weight(1f))

                if (isWide) {
                    NovaTabRow(selectedTab, onSelectTab, modifier = Modifier.weight(1f))
                }

                NovaPlanBadge(isDemo)
            }
            if (!isWide) {
                NovaTabRow(
                    selectedTab,
                    onSelectTab,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun NovaLogo(showClock: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Icon(Icons.Filled.LiveTv, contentDescription = null, tint = NovaColors.Accent)
        Text(
            "NXP 4",
            style = MaterialTheme.typography.titleMedium,
            color = NovaColors.Text,
            modifier = Modifier.padding(start = 8.dp)
        )
        if (showClock) {
            NovaClock(modifier = Modifier.padding(start = 16.dp))
        }
    }
}

@Composable
private fun NovaPlanBadge(isDemo: Boolean) {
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

@Composable
private fun NovaTabRow(selectedTab: NovaTab, onSelectTab: (NovaTab) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.Center) {
        NovaTab.entries.forEach { tab ->
            NovaTabChip(tab = tab, selected = tab == selectedTab, onClick = { onSelectTab(tab) }, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun NovaTabChip(tab: NovaTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) NovaColors.AccentDim else Color.Transparent)
            .tvFocusableClickable(shape = RoundedCornerShape(999.dp), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            tab.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else NovaColors.TextMuted,
            maxLines = 1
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
        Text(timeFormat.format(now), style = MaterialTheme.typography.titleMedium, color = NovaColors.Text, maxLines = 1)
        Text(
            dateFormat.format(now),
            style = MaterialTheme.typography.bodySmall,
            color = NovaColors.TextMuted,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}
