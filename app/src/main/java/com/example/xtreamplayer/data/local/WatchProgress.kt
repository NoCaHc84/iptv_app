package com.example.xtreamplayer.data.local

import kotlinx.serialization.Serializable

@Serializable
enum class WatchType { VOD, EPISODE }

/**
 * A "resume playback" checkpoint for a movie or series episode. Live TV has
 * no notion of resuming, so it's never tracked here. [positionMs]/[durationMs]
 * come from the player's periodic checkpoint (see PlayerScreen) — an entry
 * is only worth showing in "Continuar viendo" once it's meaningfully into
 * the content and not already finished (see DashboardViewModel's filter).
 */
@Serializable
data class WatchProgress(
    val type: WatchType,
    val id: String,
    val title: String,
    val iconPath: String? = null,
    val extension: String? = null,
    val categoryId: String? = null,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val updatedAt: Long = 0
)
