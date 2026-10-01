package com.example.xtreamplayer.smarters

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.xtreamplayer.data.model.Category
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.isFavoritesCategory
import com.example.xtreamplayer.ui.common.isRecentlyViewedCategory

internal fun categoryIcon(category: Category): ImageVector? = when {
    category.isFavoritesCategory -> Icons.Filled.Favorite
    category.isRecentlyViewedCategory -> Icons.Filled.History
    else -> null
}

/** What a catalog grid needs to know about one movie/series. */
data class CatalogEntry(
    val id: String,
    val title: String,
    val imageUrl: String?,
    val rating: String?,
    val isFavorite: Boolean
)

/**
 * The Smarters "Movies"/"Series" window: categories down the left (chips
 * on narrow screens), the selected category's poster grid on the right,
 * with the top-bar filter narrowing the grid as you type.
 */
@Composable
fun SmartersCatalogScreen(
    title: String,
    folders: List<Category>,
    categoriesState: UiState<List<Category>>,
    selectedCategoryId: String?,
    onSelectCategory: (Category) -> Unit,
    onRetryCategories: () -> Unit,
    itemsState: UiState<List<CatalogEntry>>,
    onRetryItems: () -> Unit,
    filter: String,
    onFilterChange: (String) -> Unit,
    onOpen: (CatalogEntry) -> Unit,
    onToggleFavorite: (CatalogEntry) -> Unit,
    onBack: () -> Unit
) {
    val compact = isSmartersCompact()
    SmartersBackground {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            SmartersTopBar(title, onBack = onBack, filter = filter, onFilterChange = onFilterChange)
            SmartersStateContent(categoriesState, onRetry = onRetryCategories) {
                if (compact) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(folders) { category ->
                            Box(Modifier.width(170.dp)) {
                                SmartersCategoryRow(
                                    label = category.categoryName,
                                    selected = category.categoryId == selectedCategoryId,
                                    icon = categoryIcon(category),
                                    onClick = { onSelectCategory(category) }
                                )
                            }
                        }
                    }
                    CatalogGrid(itemsState, onRetryItems, filter, onOpen, onToggleFavorite, Modifier.weight(1f))
                } else {
                    Row(Modifier.fillMaxSize()) {
                        val firstRequester = remember { FocusRequester() }
                        LaunchedEffect(Unit) { runCatching { firstRequester.requestFocus() } }
                        val selectedIndex = folders.indexOfFirst { it.categoryId == selectedCategoryId }.coerceAtLeast(0)
                        LazyColumn(
                            Modifier
                                .width(270.dp)
                                .fillMaxHeight()
                                .padding(start = 12.dp, bottom = 12.dp)
                                .background(SmartersColors.Panel, RoundedCornerShape(12.dp)),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            itemsIndexed(folders) { index, category ->
                                SmartersCategoryRow(
                                    label = category.categoryName,
                                    selected = category.categoryId == selectedCategoryId,
                                    icon = categoryIcon(category),
                                    focusRequester = if (index == selectedIndex) firstRequester else null,
                                    onClick = { onSelectCategory(category) }
                                )
                            }
                        }
                        CatalogGrid(itemsState, onRetryItems, filter, onOpen, onToggleFavorite, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogGrid(
    itemsState: UiState<List<CatalogEntry>>,
    onRetry: () -> Unit,
    filter: String,
    onOpen: (CatalogEntry) -> Unit,
    onToggleFavorite: (CatalogEntry) -> Unit,
    modifier: Modifier
) {
    Box(modifier) {
        SmartersStateContent(itemsState, onRetry = onRetry) { all ->
            val shown = remember(all, filter) {
                if (filter.isBlank()) all else all.filter { it.title.contains(filter.trim(), ignoreCase = true) }
            }
            if (shown.isEmpty()) {
                SmartersEmpty(if (filter.isBlank()) "No hay contenido en esta categoría." else "Sin resultados para \"$filter\".")
                return@SmartersStateContent
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(138.dp),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(shown) { entry ->
                    SmartersPoster(
                        title = entry.title,
                        imageUrl = entry.imageUrl,
                        rating = entry.rating,
                        isFavorite = entry.isFavorite,
                        onLongClick = { onToggleFavorite(entry) },
                        onClick = { onOpen(entry) }
                    )
                }
            }
        }
    }
}

internal fun ratingLabel(raw: String?): String? =
    raw?.toDoubleOrNull()?.takeIf { it > 0 }?.let { "%.1f".format(it) }
