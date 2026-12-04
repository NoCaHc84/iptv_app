package com.example.xtreamplayer.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.xtreamplayer.data.model.Category

/**
 * Category picker as a sliding flyout over the content instead of a
 * separate full-screen list — tap a "folders" icon to reveal it, pick a
 * category, it slides away and the grid/list underneath updates in place.
 * Feels like one continuous space instead of hopping between screens.
 */
@Composable
fun CategoryFlyout(
    visible: Boolean,
    categories: UiState<List<Category>>,
    selectedCategoryId: String?,
    onSelectCategory: (Category) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val firstItemFocusRequester = remember { FocusRequester() }
    // The scrim/panel backgrounds are only there to catch touch taps
    // (dismiss / absorb-click-through) — without canFocus = false, a D-pad
    // sees them as two giant focus targets and gets stuck highlighting the
    // whole flyout instead of reaching the category rows inside it.
    LaunchedEffect(visible) {
        if (visible) runCatching { firstItemFocusRequester.requestFocus() }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(150))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                // focusProperties must come before the focusable modifier it
                // targets — placed after clickable (as it was) it configures
                // no node, so this fillMaxSize scrim stayed focusable and
                // grabbed the D-pad's initial focus instead of the flyout.
                .focusProperties { canFocus = false }
                .clickable(onClick = onDismiss)
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInHorizontally(tween(220)) { -it },
                exit = slideOutHorizontally(tween(220)) { -it }
            ) {
                Column(
                    modifier = Modifier
                        .width(280.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface)
                        .focusProperties { canFocus = false }
                        // A real (enabled) no-op click handler, so taps on the
                        // panel are consumed here instead of falling through
                        // to the scrim's onDismiss behind it.
                        .clickable(onClick = {})
                ) {
                    Text(
                        "Carpetas",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(20.dp)
                    )
                    StateContent(categories, onRetry = onRetry) { list ->
                        LazyColumn(Modifier.fillMaxSize()) {
                            itemsIndexed(list, key = { _, category -> category.categoryId }) { index, category ->
                                val isSelected = category.categoryId == selectedCategoryId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (index == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier)
                                        .tvFocusableClickable { onSelectCategory(category) }
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        category.categoryName,
                                        modifier = Modifier.padding(start = 16.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}
