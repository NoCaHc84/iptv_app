@file:OptIn(ExperimentalFoundationApi::class)

package com.example.xtreamplayer.smarters

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.xtreamplayer.ui.common.UiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SmartersBackground(backdropUrl: String? = null, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(SmartersBackgroundBrush)) {
        if (backdropUrl != null) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.18f,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(SmartersColors.BgStart.copy(alpha = 0.55f), SmartersColors.BgEnd.copy(alpha = 0.95f)))
                )
            )
        }
        content()
    }
}

/**
 * Click + long-press/MENU (used to toggle favorites) with the v3 focus
 * treatment: white outline and a slight zoom.
 */
@Composable
fun Modifier.smartersFocusable(
    shape: Shape = RoundedCornerShape(10.dp),
    zoom: Float = 1.04f,
    focusedFill: Color? = null,
    onFocused: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) zoom else 1f, label = "focusZoom")
    LaunchedEffect(isFocused) { if (isFocused) onFocused?.invoke() }
    return this
        .scale(scale)
        .clip(shape)
        .then(if (isFocused && focusedFill != null) Modifier.background(focusedFill, shape) else Modifier)
        .border(if (isFocused) 2.5.dp else 0.dp, if (isFocused) Color.White else Color.Transparent, shape)
        .onPreviewKeyEvent { event ->
            if (onLongClick != null && event.type == KeyEventType.KeyDown && event.key == Key.Menu) {
                onLongClick(); true
            } else false
        }
        .combinedClickable(interactionSource = interactionSource, indication = null, onLongClick = onLongClick, onClick = onClick)
}

@Composable
fun SmartersClock(modifier: Modifier = Modifier, alignEnd: Boolean = true) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }
    Column(modifier, horizontalAlignment = if (alignEnd) Alignment.End else Alignment.CenterHorizontally) {
        Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)), style = MaterialTheme.typography.titleLarge, color = SmartersColors.Text)
        Text(
            SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(now)).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.bodySmall,
            color = SmartersColors.TextMuted
        )
    }
}

@Composable
fun SmartersLogo(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(34.dp)
                .background(Brush.linearGradient(SmartersColors.LiveGradient), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("N", fontWeight = FontWeight.Black, fontSize = 20.sp, color = Color.White)
        }
        Text("  NXP", fontWeight = FontWeight.Black, fontSize = 22.sp, color = SmartersColors.Text)
        Text(" 3", fontWeight = FontWeight.Black, fontSize = 22.sp, color = SmartersColors.Accent)
    }
}

/** Round icon button for top bars. */
@Composable
fun SmartersIconButton(icon: ImageVector, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .size(44.dp)
            .smartersFocusable(shape = CircleShape, zoom = 1.1f, onClick = onClick)
            .background(Color.White.copy(alpha = 0.08f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = SmartersColors.Text, modifier = Modifier.size(22.dp))
    }
}

/**
 * Section top bar: back, uppercase title, optional live filter box (the
 * search-in-this-section field Smarters has on every list), clock.
 */
@Composable
fun SmartersTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    filter: String? = null,
    onFilterChange: ((String) -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (onBack != null) SmartersIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Volver", onClick = onBack)
        Text(title.uppercase(), style = MaterialTheme.typography.headlineMedium, color = SmartersColors.Text, maxLines = 1)
        Spacer(Modifier.weight(1f))
        if (filter != null && onFilterChange != null) SmartersFilterBox(filter, onFilterChange, Modifier.width(260.dp))
        actions()
        SmartersClock()
    }
}

@Composable
fun SmartersFilterBox(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = SmartersColors.TextMuted, modifier = Modifier.size(20.dp))
        Box(Modifier.padding(start = 8.dp).weight(1f)) {
            if (value.isEmpty()) Text("Buscar…", color = SmartersColors.TextFaint, style = MaterialTheme.typography.bodyMedium)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = SmartersColors.Text, fontSize = 14.sp),
                cursorBrush = SolidColor(SmartersColors.Accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Left-column category row (selected = gradient fill, as in Smarters). */
@Composable
fun SmartersCategoryRow(
    label: String,
    selected: Boolean,
    icon: ImageVector? = null,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .smartersFocusable(shape = shape, zoom = 1.02f, focusedFill = Color.White.copy(alpha = 0.10f), onClick = onClick)
            .then(if (selected) Modifier.background(Brush.horizontalGradient(SmartersColors.ButtonGradient), shape) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = SmartersColors.Text, modifier = Modifier.size(18.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color.White else SmartersColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Poster tile: artwork, rating badge, favorite heart, title underneath. */
@Composable
fun SmartersPoster(
    title: String,
    imageUrl: String?,
    modifier: Modifier = Modifier,
    rating: String? = null,
    isFavorite: Boolean = false,
    progress: Float? = null,
    aspectRatio: Float = 2f / 3f,
    contentScale: ContentScale = ContentScale.Crop,
    focusRequester: FocusRequester? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .smartersFocusable(shape = RoundedCornerShape(10.dp), zoom = 1.06f, onLongClick = onLongClick, onClick = onClick)
                .background(SmartersColors.PanelHigh)
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize().padding(if (contentScale == ContentScale.Fit) 14.dp else 0.dp)
                )
            } else {
                Text(title, color = SmartersColors.TextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.Center).padding(8.dp), maxLines = 3)
            }
            if (rating != null) {
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = SmartersColors.Star, modifier = Modifier.size(12.dp))
                    Text(" $rating", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }
            if (isFavorite) {
                Icon(
                    Icons.Filled.Favorite, contentDescription = null, tint = SmartersColors.Heart,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp)
                )
            }
            if (progress != null) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(0.dp)) {
                    Box(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).padding(top = 4.dp))
                    Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).background(SmartersColors.Accent).padding(top = 4.dp))
                }
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.bodySmall,
            color = SmartersColors.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp)
        )
    }
}

/** Gradient pill button (PLAY / ADD USER / RETRY). */
@Composable
fun SmartersButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    gradient: List<Color> = SmartersColors.ButtonGradient,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .smartersFocusable(shape = shape, zoom = 1.06f, onClick = onClick)
            .background(Brush.horizontalGradient(gradient), shape)
            .padding(horizontal = 26.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

/** Translucent secondary button. */
@Composable
fun SmartersGhostButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, iconTint: Color = Color.White, onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier
            .smartersFocusable(shape = shape, zoom = 1.06f, onClick = onClick)
            .background(Color.White.copy(alpha = 0.10f), shape)
            .padding(horizontal = 22.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
fun <T> SmartersStateContent(state: UiState<T>, onRetry: (() -> Unit)? = null, content: @Composable (T) -> Unit) {
    when (state) {
        is UiState.Idle -> Unit
        is UiState.Loading -> SmartersLoading()
        is UiState.Success -> content(state.data)
        is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(state.message, color = SmartersColors.Error, modifier = Modifier.padding(horizontal = 32.dp))
                if (onRetry != null) SmartersButton("Reintentar", onClick = onRetry)
            }
        }
    }
}

@Composable
fun SmartersLoading(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = SmartersColors.Accent, strokeWidth = 4.dp, modifier = Modifier.size(44.dp))
    }
}

@Composable
fun SmartersEmpty(message: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(message, color = SmartersColors.TextMuted, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(32.dp))
    }
}

@Composable
fun isSmartersCompact(): Boolean = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 640
