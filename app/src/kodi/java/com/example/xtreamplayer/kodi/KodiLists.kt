package com.example.xtreamplayer.kodi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Kodi "List" view. Every level below the root starts with the ".." parent
 * entry (Kodi's way of going up a folder, in addition to BACK). Focus lands
 * on [initialIndex] whenever [listKey] changes, so going back up a level
 * puts the cursor on the folder you came out of, as Kodi does.
 */
@Composable
fun <T> KodiItemList(
    items: List<T>,
    listKey: Any,
    modifier: Modifier = Modifier,
    initialIndex: Int = 0,
    onParent: (() -> Unit)? = null,
    onFocusedIndex: (Int) -> Unit = {},
    row: @Composable (item: T, index: Int, focusRequester: FocusRequester?, onFocused: () -> Unit) -> Unit
) {
    val offset = if (onParent != null) 1 else 0
    val target = if (items.isEmpty()) -1 else initialIndex.coerceIn(0, items.lastIndex)
    val listState = remember(listKey) { LazyListState(firstVisibleItemIndex = (target + offset - 3).coerceAtLeast(0)) }
    val requester = remember(listKey) { FocusRequester() }

    LaunchedEffect(listKey, items.isEmpty()) {
        // Give the lazy list a frame to compose the target row first.
        delay(60)
        runCatching { requester.requestFocus() }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        if (onParent != null) {
            item(key = "__parent__") {
                KodiListRow(
                    label = "..",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    focusRequester = if (target < 0) requester else null,
                    onClick = onParent
                )
            }
        }
        itemsIndexed(items) { index, item ->
            row(item, index, if (index == target) requester else null) { onFocusedIndex(index) }
        }
    }
}

/** Kodi "Muro" (wall) view: poster grid, same focus/".." behavior as [KodiItemList]. */
@Composable
fun <T> KodiItemGrid(
    items: List<T>,
    listKey: Any,
    modifier: Modifier = Modifier,
    minCellWidth: Int = 130,
    initialIndex: Int = 0,
    onParent: (() -> Unit)? = null,
    onFocusedIndex: (Int) -> Unit = {},
    cell: @Composable (item: T, index: Int, focusRequester: FocusRequester?, onFocused: () -> Unit) -> Unit
) {
    val target = if (items.isEmpty()) -1 else initialIndex.coerceIn(0, items.lastIndex)
    val gridState = remember(listKey) { LazyGridState(firstVisibleItemIndex = target.coerceAtLeast(0)) }
    val requester = remember(listKey) { FocusRequester() }

    LaunchedEffect(listKey, items.isEmpty()) {
        delay(60)
        runCatching { requester.requestFocus() }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minCellWidth.dp),
        state = gridState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (onParent != null && items.isEmpty()) {
            item(key = "__parent__") {
                KodiListRow(label = "..", icon = Icons.AutoMirrored.Filled.ArrowBack, focusRequester = requester, onClick = onParent)
            }
        }
        itemsIndexed(items) { index, item ->
            cell(item, index, if (index == target) requester else null) { onFocusedIndex(index) }
        }
    }
}

enum class KodiViewMode(val label: String) { LIST("Lista"), WALL("Muro") }
