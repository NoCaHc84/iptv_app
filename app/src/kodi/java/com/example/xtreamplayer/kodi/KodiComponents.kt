@file:OptIn(ExperimentalFoundationApi::class)

package com.example.xtreamplayer.kodi

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.xtreamplayer.ui.common.UiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Kodi's backdrop: the dark gradient, with the focused item's artwork
 * ("fanart") faded in behind everything — the single most recognizable
 * trait of the Estuary skin.
 */
@Composable
fun KodiBackground(fanartUrl: String? = null, content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(KodiBackgroundBrush)
    ) {
        Crossfade(targetState = fanartUrl, label = "fanart") { url ->
            if (url != null) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.22f,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(KodiColors.BgBottom.copy(alpha = 0.92f), KodiColors.BgBottom.copy(alpha = 0.45f))
                    )
                )
        )
        content()
    }
}

/** Top-right "HH:mm" + date, as on every Kodi window. */
@Composable
fun KodiClock(modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }
    val time = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)) }
    val date = remember(now) { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(now)) }
    Column(modifier, horizontalAlignment = Alignment.End) {
        Text(time, style = MaterialTheme.typography.headlineLarge, color = KodiColors.Text)
        Text(date.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = KodiColors.TextMuted)
    }
}

/** Window header: section title (+ breadcrumb path) on the left, clock on the right. */
@Composable
fun KodiHeader(title: String, path: String? = null, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = KodiColors.Text, maxLines = 1)
            if (!path.isNullOrBlank()) {
                Text(
                    path,
                    style = MaterialTheme.typography.bodyMedium,
                    color = KodiColors.Accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        KodiClock()
    }
}

/**
 * Click + long-press + the remote's MENU key (Kodi's "context menu"
 * button), with Kodi's solid accent highlight while focused.
 */
@Composable
fun Modifier.kodiFocusable(
    shape: Shape = RectangleShape,
    focusedBackground: Color = KodiColors.Accent,
    onFocused: (() -> Unit)? = null,
    onContextMenu: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    LaunchedEffect(isFocused) { if (isFocused) onFocused?.invoke() }
    return this
        .clip(shape)
        .background(if (isFocused) focusedBackground else Color.Transparent, shape)
        .onPreviewKeyEvent { event ->
            if (onContextMenu != null && event.type == KeyEventType.KeyDown && event.key == Key.Menu) {
                onContextMenu()
                true
            } else {
                false
            }
        }
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onLongClick = onContextMenu,
            onClick = onClick
        )
}

/** One Kodi "List" view row: optional thumb/number, label, right-aligned label2. */
@Composable
fun KodiListRow(
    label: String,
    modifier: Modifier = Modifier,
    label2: String? = null,
    number: String? = null,
    imageUrl: String? = null,
    icon: ImageVector? = null,
    isFavorite: Boolean = false,
    isCurrent: Boolean = false,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    onContextMenu: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .kodiFocusable(onFocused = onFocused, onContextMenu = onContextMenu, onClick = onClick)
            .height(54.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (number != null) {
            Text(number, style = MaterialTheme.typography.bodyMedium, color = KodiColors.TextMuted, modifier = Modifier.width(40.dp))
        }
        when {
            imageUrl != null -> AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(38.dp)
            )
            icon != null -> Icon(icon, contentDescription = null, tint = KodiColors.Text, modifier = Modifier.size(26.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isCurrent) KodiColors.Accent else KodiColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (isFavorite) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = KodiColors.Star, modifier = Modifier.size(18.dp))
        }
        if (label2 != null) {
            Text(label2, style = MaterialTheme.typography.bodyMedium, color = KodiColors.TextMuted, maxLines = 1)
        }
    }
}

/** Folder row helper — Kodi shows sources/categories as plain folders. */
@Composable
fun KodiFolderRow(
    label: String,
    modifier: Modifier = Modifier,
    label2: String? = null,
    icon: ImageVector = Icons.Filled.Folder,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    onClick: () -> Unit
) = KodiListRow(
    label = label,
    modifier = modifier,
    label2 = label2,
    icon = icon,
    focusRequester = focusRequester,
    onFocused = onFocused,
    onClick = onClick
)

/** Poster tile used by home widgets and the "Muro" (wall) view. */
@Composable
fun KodiPoster(
    title: String,
    imageUrl: String?,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 2f / 3f,
    contentScale: ContentScale = ContentScale.Crop,
    progress: Float? = null,
    isFavorite: Boolean = false,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    onContextMenu: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    LaunchedEffect(isFocused) { if (isFocused) onFocused?.invoke() }
    val shape = RoundedCornerShape(4.dp)
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .clip(shape)
                .background(KodiColors.PanelSolid)
                .border(if (isFocused) 3.dp else 0.dp, if (isFocused) KodiColors.Accent else Color.Transparent, shape)
                .onPreviewKeyEvent { event ->
                    if (onContextMenu != null && event.type == KeyEventType.KeyDown && event.key == Key.Menu) {
                        onContextMenu(); true
                    } else false
                }
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onLongClick = onContextMenu,
                    onClick = onClick
                )
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize().padding(if (contentScale == ContentScale.Fit) 12.dp else 0.dp)
                )
            } else {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = KodiColors.TextMuted,
                    modifier = Modifier.align(Alignment.Center).padding(8.dp),
                    maxLines = 3
                )
            }
            if (isFavorite) {
                Icon(
                    Icons.Filled.Star, contentDescription = null, tint = KodiColors.Star,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp)
                )
            }
            if (progress != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).background(KodiColors.Accent))
                }
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.bodySmall,
            color = if (isFocused) KodiColors.Text else KodiColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

/** Flat Kodi button (dialog/info-screen style). */
@Composable
fun KodiButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    Row(
        modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .kodiFocusable(shape = RoundedCornerShape(3.dp), onClick = onClick)
            .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(3.dp))
            .widthIn(min = 150.dp)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = KodiColors.Text, modifier = Modifier.size(22.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = KodiColors.Text)
    }
}

data class KodiMenuOption(val label: String, val action: () -> Unit)

/** Kodi's context menu: a narrow centered list dialog. */
@Composable
fun KodiContextMenu(title: String, options: List<KodiMenuOption>, onDismiss: () -> Unit) {
    val first = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(380.dp)
                .background(KodiColors.PanelSolid, RoundedCornerShape(4.dp))
                .padding(vertical = 10.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = KodiColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
            )
            options.forEachIndexed { index, option ->
                KodiListRow(
                    label = option.label,
                    focusRequester = if (index == 0) first else null,
                    onClick = {
                        onDismiss()
                        option.action()
                    }
                )
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

/** Kodi-styled equivalent of the shared StateContent. */
@Composable
fun <T> KodiStateContent(state: UiState<T>, onRetry: (() -> Unit)? = null, content: @Composable (T) -> Unit) {
    when (state) {
        is UiState.Idle -> Unit
        is UiState.Loading -> KodiBusy()
        is UiState.Success -> content(state.data)
        is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(state.message, color = KodiColors.Error, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 32.dp))
                if (onRetry != null) {
                    val retry = remember { FocusRequester() }
                    KodiButton("Reintentar", focusRequester = retry, onClick = onRetry)
                    LaunchedEffect(Unit) { runCatching { retry.requestFocus() } }
                }
            }
        }
    }
}

/** Kodi's "busy" spinner. */
@Composable
fun KodiBusy(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CircularProgressIndicator(color = KodiColors.Accent, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
            Text("Trabajando…", color = KodiColors.TextMuted, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun KodiEmpty(message: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(message, color = KodiColors.TextMuted, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(32.dp))
    }
}

/** Bottom-right "12 / 340" item counter of Kodi list windows. */
@Composable
fun KodiCounter(position: Int, total: Int, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = 32.dp, vertical = 10.dp)) {
        Spacer(Modifier.weight(1f))
        Text(
            "${if (total == 0) 0 else position + 1} / $total",
            style = MaterialTheme.typography.bodySmall,
            color = KodiColors.TextMuted
        )
    }
}
