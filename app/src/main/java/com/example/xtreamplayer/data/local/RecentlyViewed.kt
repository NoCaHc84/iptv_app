package com.example.xtreamplayer.data.local

import kotlinx.serialization.Serializable

@Serializable
enum class RecentType { LIVE, VOD, SERIES }

/** A "you recently watched this" log entry — separate from [WatchProgress]
 *  (which only tracks an in-progress resume position for VOD/episodes) since
 *  this also covers live TV, and isn't filtered by how far into it you got. */
@Serializable
data class RecentlyViewed(
    val type: RecentType,
    val id: String,
    val name: String,
    val iconPath: String? = null,
    val extension: String? = null,
    val categoryId: String? = null,
    val viewedAt: Long = 0
)
