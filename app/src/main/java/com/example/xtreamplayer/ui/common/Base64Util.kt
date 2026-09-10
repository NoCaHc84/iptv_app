package com.example.xtreamplayer.ui.common

import android.util.Base64

/** Xtream Codes EPG fields (title/description) are base64-encoded UTF-8 text. */
fun decodeEpgText(value: String?): String {
    if (value.isNullOrBlank()) return ""
    return try {
        String(Base64.decode(value, Base64.DEFAULT), Charsets.UTF_8)
    } catch (e: IllegalArgumentException) {
        value
    }
}
