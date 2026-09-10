package com.example.xtreamplayer.ui.common

private const val GRACE_PERIOD_MS = 30 * 60 * 1000L

/**
 * Once the parental PIN is entered correctly, don't ask again for a short
 * while — without this, browsing between several adult folders/items in the
 * same sitting means re-typing the PIN every single tap, which reads as
 * broken rather than secure. In-memory only (not persisted), so it resets
 * naturally on process death — someone picking the phone back up later
 * still needs the PIN, but the current session gets 30 minutes of grace.
 */
object PinGraceState {
    private var verifiedUntilMs: Long = 0L

    fun markVerified() {
        verifiedUntilMs = System.currentTimeMillis() + GRACE_PERIOD_MS
    }

    fun isValid(): Boolean = System.currentTimeMillis() < verifiedUntilMs

    fun clear() {
        verifiedUntilMs = 0L
    }
}
