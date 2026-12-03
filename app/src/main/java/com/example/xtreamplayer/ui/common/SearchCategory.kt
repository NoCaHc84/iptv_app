package com.example.xtreamplayer.ui.common

import com.example.xtreamplayer.data.model.Category

/** Sentinel id for a synthetic "Search" row pinned at the top of a section's
 *  category list in 10-foot UIs (the Kodi skin) that have no search field of
 *  their own. Selecting it is an action, not a folder to open — callers must
 *  branch on [isSearchCategory] before the normal open/gate path, the same
 *  way [isSyntheticFolder] folders are branched on, but without going
 *  through [rememberCategoryGate] (it isn't adult content to gate). */
const val SEARCH_CATEGORY_ID = "__search__"

fun searchCategory(name: String): Category = Category(categoryId = SEARCH_CATEGORY_ID, categoryName = name)

val Category.isSearchCategory: Boolean get() = categoryId == SEARCH_CATEGORY_ID
