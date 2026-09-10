package com.example.xtreamplayer.ui.common

import com.example.xtreamplayer.data.model.Category

/** Sentinel id for the synthetic "Favorites" folder injected at the top of
 * each section's category flyout (Live/Movies/Series), so favorites of that
 * type are reachable without leaving the section. */
const val FAVORITES_CATEGORY_ID = "__favorites__"

fun favoritesCategory(name: String): Category = Category(categoryId = FAVORITES_CATEGORY_ID, categoryName = name)

val Category.isFavoritesCategory: Boolean get() = categoryId == FAVORITES_CATEGORY_ID

/** Same idea as the Favorites folder, for a "recently viewed" folder pinned
 *  right after it in each section's flyout. */
const val RECENTLY_VIEWED_CATEGORY_ID = "__recently_viewed__"

fun recentlyViewedCategory(name: String): Category = Category(categoryId = RECENTLY_VIEWED_CATEGORY_ID, categoryName = name)

val Category.isRecentlyViewedCategory: Boolean get() = categoryId == RECENTLY_VIEWED_CATEGORY_ID

/** True for either synthetic folder — both mix items from any real category
 *  (including adult ones) without themselves being adult-flagged, so callers
 *  gate per item inside them instead of once at folder-open time. */
val Category.isSyntheticFolder: Boolean get() = isFavoritesCategory || isRecentlyViewedCategory
