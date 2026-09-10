package com.example.xtreamplayer.data.model

import com.example.xtreamplayer.data.remote.FlexibleStringSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

/**
 * Xtream Codes panels are inconsistent about whether numeric-looking fields
 * come back as JSON numbers or as strings, so every "id" style field below
 * is typed as String and coerced from either representation. See
 * [com.example.xtreamplayer.data.remote.FlexibleStringSerializer].
 */

@Serializable
data class UserInfo(
    @SerialName("username") val username: String? = null,
    @SerialName("password") val password: String? = null,
    @SerialName("auth") val auth: Int? = null,
    @SerialName("status") val status: String? = null,
    @SerialName("exp_date") val expDate: String? = null,
    @SerialName("is_trial") val isTrial: String? = null,
    @SerialName("active_cons") val activeConnections: String? = null,
    @SerialName("max_connections") val maxConnections: String? = null,
    @SerialName("message") val message: String? = null
)

@Serializable
data class ServerInfo(
    @SerialName("url") val url: String? = null,
    @SerialName("port") val port: String? = null,
    @SerialName("https_port") val httpsPort: String? = null,
    @SerialName("server_protocol") val serverProtocol: String? = null,
    @SerialName("timezone") val timezone: String? = null
)

@Serializable
data class AuthResponse(
    @SerialName("user_info") val userInfo: UserInfo? = null,
    @SerialName("server_info") val serverInfo: ServerInfo? = null
)

@Serializable
data class Category(
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("category_id") val categoryId: String = "",
    @SerialName("category_name") val categoryName: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("parent_id") val parentId: String? = null
)

@Serializable
data class LiveStream(
    @SerialName("num") val num: Int? = null,
    // Some Xtream panels have a handful of corrupted catalog entries with
    // null names/ids — coerceInputValues (see NetworkModule) falls back to
    // these defaults instead of throwing and taking the whole list down.
    @SerialName("name") val name: String = "",
    @SerialName("stream_type") val streamType: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("stream_id") val streamId: String = "",
    @SerialName("stream_icon") val streamIcon: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("epg_channel_id") val epgChannelId: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("category_id") val categoryId: String? = null
)

@Serializable
data class VodStream(
    @SerialName("num") val num: Int? = null,
    // See the note on LiveStream.name above — real panels do send null here.
    @SerialName("name") val name: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("stream_id") val streamId: String = "",
    @SerialName("stream_icon") val streamIcon: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("category_id") val categoryId: String? = null,
    @SerialName("container_extension") val containerExtension: String? = null,
    @SerialName("rating") val rating: String? = null,
    @SerialName("added") val added: String? = null
)

@Serializable
data class VodInfoResponse(
    @SerialName("info") val info: VodInfo? = null,
    @SerialName("movie_data") val movieData: VodStream? = null
)

@Serializable
data class VodInfo(
    @SerialName("name") val name: String? = null,
    @SerialName("plot") val plot: String? = null,
    @SerialName("cast") val cast: String? = null,
    @SerialName("director") val director: String? = null,
    @SerialName("genre") val genre: String? = null,
    @SerialName("releasedate") val releaseDate: String? = null,
    @SerialName("rating") val rating: String? = null,
    @SerialName("duration") val duration: String? = null,
    @SerialName("cover_big") val coverBig: String? = null
)

@Serializable
data class Series(
    @SerialName("num") val num: Int? = null,
    @SerialName("name") val name: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("series_id") val seriesId: String = "",
    @SerialName("cover") val cover: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("category_id") val categoryId: String? = null,
    @SerialName("plot") val plot: String? = null,
    @SerialName("rating") val rating: String? = null,
    @SerialName("releaseDate") val releaseDate: String? = null,
    @SerialName("last_modified") val added: String? = null
)

@Serializable
data class SeriesInfoResponse(
    @SerialName("info") val info: SeriesInfo? = null,
    @SerialName("episodes") val episodes: Map<String, List<Episode>>? = null
)

@Serializable
data class SeriesInfo(
    @SerialName("name") val name: String? = null,
    @SerialName("plot") val plot: String? = null,
    @SerialName("cast") val cast: String? = null,
    @SerialName("genre") val genre: String? = null,
    @SerialName("cover") val cover: String? = null
)

@Serializable
data class Episode(
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("id") val id: String = "",
    @SerialName("title") val title: String? = null,
    @SerialName("container_extension") val containerExtension: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("season") val season: String? = null,
    @SerialName("episode_num") val episodeNum: Int? = null
)

@Serializable
data class EpgListing(
    @SerialName("id") val id: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("description") val description: String? = null,
    @SerialName("start") val start: String? = null,
    @SerialName("end") val end: String? = null,
    @SerialName("now_playing") val nowPlaying: Int? = null
)

@Serializable
data class ShortEpgResponse(
    @SerialName("epg_listings") val epgListings: List<EpgListing> = emptyList()
)
