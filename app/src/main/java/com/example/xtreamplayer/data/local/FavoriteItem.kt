package com.example.xtreamplayer.data.local

import kotlinx.serialization.Serializable

@Serializable
enum class FavoriteType { LIVE, VOD, SERIES }

@Serializable
data class FavoriteItem(
    val type: FavoriteType,
    val id: String,
    val name: String,
    val iconPath: String? = null,
    /** Only meaningful for VOD, needed to build the playback URL without another API call. */
    val extension: String? = null,
    /** Source category id, so favorites can be checked against the adult-content PIN gate without another API call. */
    val categoryId: String? = null
)
