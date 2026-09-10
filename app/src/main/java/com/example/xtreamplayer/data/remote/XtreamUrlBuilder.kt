package com.example.xtreamplayer.data.remote

/**
 * Builds the fixed URLs the Xtream Codes API and stream server expose,
 * given the base panel URL the user typed at login (e.g.
 * "http://my-panel.example.com:8080").
 */
class XtreamUrlBuilder(rawBaseUrl: String) {

    val baseUrl: String = rawBaseUrl.trim().trimEnd('/')

    val playerApiUrl: String
        get() = "$baseUrl/player_api.php"

    fun xmltvUrl(username: String, password: String): String =
        "$baseUrl/xmltv.php?username=$username&password=$password"

    fun liveStreamUrl(username: String, password: String, streamId: String, extension: String = "m3u8"): String =
        "$baseUrl/live/$username/$password/$streamId.$extension"

    fun vodStreamUrl(username: String, password: String, streamId: String, extension: String): String =
        "$baseUrl/movie/$username/$password/$streamId.$extension"

    fun seriesEpisodeUrl(username: String, password: String, episodeId: String, extension: String): String =
        "$baseUrl/series/$username/$password/$episodeId.$extension"

    fun streamIconUrl(iconPath: String?): String? {
        if (iconPath.isNullOrBlank()) return null
        return if (iconPath.startsWith("http")) iconPath else "$baseUrl/$iconPath"
    }

    companion object {
        /**
         * Normalizes user input like "myserver.com:8080" into "http://myserver.com:8080".
         * Also repairs the common typo of a protocol without its "//" (e.g.
         * "http:myserver.com:8080"), which would otherwise get "http://"
         * prepended on top of it and produce a broken URL.
         */
        fun normalize(input: String): String {
            val trimmed = input.trim()
            return when {
                trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
                trimmed.startsWith("https:") -> "https://" + trimmed.removePrefix("https:").trimStart('/')
                trimmed.startsWith("http:") -> "http://" + trimmed.removePrefix("http:").trimStart('/')
                else -> "http://$trimmed"
            }
        }
    }
}
