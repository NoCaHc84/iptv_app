package com.example.xtreamplayer.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.data.model.LiveStream
import com.example.xtreamplayer.data.remote.XmltvProgramme
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.StateContent
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.tvFocusableClickable
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CHANNEL_COLUMN_WIDTH = 160.dp
private val ROW_HEIGHT = 76.dp
private val HEADER_HEIGHT = 36.dp
private val MINUTE_WIDTH = 3.dp

@Composable
fun GuideScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val viewModel: GuideViewModel = viewModel(factory = ViewModelFactory { GuideViewModel(repository) })
    val channelsState by viewModel.channels.collectAsState()
    val programmes by viewModel.programmes.collectAsState()
    val gatedPlay = rememberGatedPlay(onPlay)

    Scaffold { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            StateContent(channelsState, onRetry = viewModel::load) { channels ->
                val guideChannels = channels.filter { !it.epgChannelId.isNullOrBlank() }
                if (guideChannels.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Ningún canal reporta un id de EPG; el panel no expone guía para ellos.",
                            modifier = Modifier.padding(32.dp)
                        )
                    }
                } else {
                    GuideGrid(
                        channels = guideChannels,
                        programmes = programmes,
                        windowStart = viewModel.windowStart,
                        windowEnd = viewModel.windowEnd,
                        iconUrl = viewModel::iconUrl,
                        onPlay = {
                            viewModel.recordRecentlyViewed(it)
                            gatedPlay(it.categoryId, it.name, viewModel.streamUrl(it))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideGrid(
    channels: List<LiveStream>,
    programmes: Map<String, List<XmltvProgramme>>,
    windowStart: Long,
    windowEnd: Long,
    iconUrl: (String?) -> String?,
    onPlay: (LiveStream) -> Unit
) {
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val totalMinutes = ((windowEnd - windowStart) / 60_000L).toInt().coerceAtLeast(1)
    val timelineWidth = MINUTE_WIDTH * totalMinutes

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.height(HEADER_HEIGHT)) {
            Box(Modifier.width(CHANNEL_COLUMN_WIDTH).fillMaxHeight())
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(horizontalScroll)
            ) {
                TimeRuler(windowStart, windowEnd, timelineWidth)
            }
        }

        Row(Modifier.weight(1f)) {
            Column(
                Modifier
                    .width(CHANNEL_COLUMN_WIDTH)
                    .fillMaxHeight()
                    .verticalScroll(verticalScroll)
            ) {
                channels.forEach { channel ->
                    ChannelLabel(channel, iconUrl(channel.streamIcon)) { onPlay(channel) }
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(horizontalScroll)
                    .verticalScroll(verticalScroll)
            ) {
                Column(Modifier.width(timelineWidth)) {
                    channels.forEach { channel ->
                        ProgrammeRow(
                            programmes = programmes[channel.epgChannelId].orEmpty(),
                            windowStart = windowStart,
                            windowEnd = windowEnd,
                            timelineWidth = timelineWidth,
                            onPlay = { onPlay(channel) }
                        )
                    }
                }
                NowIndicator(windowStart, windowEnd, timelineWidth)
            }
        }
    }
}

@Composable
private fun TimeRuler(windowStart: Long, windowEnd: Long, timelineWidth: Dp) {
    val format = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val marks = mutableListOf<Pair<Long, String>>()
    var cursor = (windowStart / 3_600_000L) * 3_600_000L + 3_600_000L
    while (cursor < windowEnd) {
        marks.add(cursor to format.format(Date(cursor)))
        cursor += 3_600_000L
    }
    Box(Modifier.width(timelineWidth).fillMaxHeight()) {
        marks.forEach { (time, label) ->
            val offset = MINUTE_WIDTH * ((time - windowStart) / 60_000L).toInt()
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = offset + 4.dp)
            )
        }
    }
}

@Composable
private fun ChannelLabel(channel: LiveStream, iconUrl: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(ROW_HEIGHT)
            .fillMaxWidth()
            .tvFocusableClickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        channel.num?.let { num ->
            Text(
                text = num.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
            )
        }
        AsyncImage(
            model = iconUrl,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(32.dp)
        )
        Text(channel.name, style = MaterialTheme.typography.bodySmall, maxLines = 2)
    }
}

@Composable
private fun ProgrammeRow(
    programmes: List<XmltvProgramme>,
    windowStart: Long,
    windowEnd: Long,
    timelineWidth: Dp,
    onPlay: () -> Unit
) {
    Box(Modifier.height(ROW_HEIGHT).width(timelineWidth)) {
        if (programmes.isEmpty()) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(timelineWidth)
                    .padding(2.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .clickable(onClick = onPlay)
            )
        }
        programmes.forEach { programme ->
            val clampedStart = programme.startMillis.coerceAtLeast(windowStart)
            val clampedEnd = programme.stopMillis.coerceAtMost(windowEnd)
            if (clampedEnd <= clampedStart) return@forEach
            val offset = MINUTE_WIDTH * ((clampedStart - windowStart) / 60_000L).toInt()
            val width = MINUTE_WIDTH * (((clampedEnd - clampedStart) / 60_000L).toInt().coerceAtLeast(1))
            val isNow = System.currentTimeMillis() in programme.startMillis..programme.stopMillis

            Box(
                modifier = Modifier
                    .padding(start = offset, top = 2.dp, bottom = 2.dp)
                    .width(width)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isNow) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant)
                    .border(
                        width = if (isNow) 1.dp else 0.dp,
                        color = if (isNow) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable(onClick = onPlay)
                    .padding(6.dp)
            ) {
                Text(
                    text = programme.title,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun NowIndicator(windowStart: Long, windowEnd: Long, timelineWidth: Dp) {
    val now = System.currentTimeMillis()
    if (now !in windowStart..windowEnd) return
    val offset = MINUTE_WIDTH * ((now - windowStart) / 60_000L).toInt()
    Box(
        Modifier
            .padding(start = offset)
            .width(2.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.primary)
    )
}
