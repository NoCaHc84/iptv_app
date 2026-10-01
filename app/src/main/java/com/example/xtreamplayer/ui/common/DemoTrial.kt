package com.example.xtreamplayer.ui.common

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xtreamplayer.BuildConfig

/**
 * Demo flavor's one-hour trial. Counts *usage* time (app visible, PiP
 * included) rather than wall-clock time since install, so a demo left
 * installed for days before a presentation still has its full hour; it's
 * measured with elapsedRealtime deltas, so changing the device clock
 * doesn't refund anything. Once used up the flag is permanent — it lives in
 * this app's private storage, which only goes away with an uninstall (the
 * demo manifest also disables Auto Backup so a reinstall can't restore it).
 */
object DemoTrial {
    private const val PREFS = "demo_trial"
    private const val KEY_USED_MS = "used_ms"
    private const val KEY_EXPIRED = "expired"
    private const val SAVE_EVERY_MS = 5_000L

    val limitMs: Long = BuildConfig.DEMO_TOTAL_USAGE_SECONDS * 1000L
    val isEnabled: Boolean get() = BuildConfig.IS_DEMO_BUILD && limitMs > 0

    private var prefs: SharedPreferences? = null
    private var unsavedMs = 0L

    var usedMs: Long by mutableLongStateOf(0L)
        private set
    var expired: Boolean by mutableStateOf(false)
        private set

    val remainingMs: Long get() = (limitMs - usedMs).coerceAtLeast(0L)

    fun init(context: Context) {
        if (!isEnabled || prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        usedMs = p.getLong(KEY_USED_MS, 0L)
        expired = p.getBoolean(KEY_EXPIRED, false) || usedMs >= limitMs
    }

    fun addUsage(deltaMs: Long) {
        if (!isEnabled || expired || deltaMs <= 0) return
        usedMs += deltaMs
        unsavedMs += deltaMs
        if (usedMs >= limitMs) {
            expired = true
            // commit (not apply): the lock must survive even if the process dies right now.
            prefs?.edit()?.putLong(KEY_USED_MS, usedMs)?.putBoolean(KEY_EXPIRED, true)?.commit()
            unsavedMs = 0
        } else if (unsavedMs >= SAVE_EVERY_MS) {
            flush()
        }
    }

    fun flush() {
        if (!isEnabled) return
        prefs?.edit()?.putLong(KEY_USED_MS, usedMs)?.apply()
        unsavedMs = 0
    }
}

fun formatDemoRemaining(ms: Long): String {
    val totalMinutes = (ms + 59_999) / 60_000
    return if (totalMinutes >= 60) "${totalMinutes / 60} h ${totalMinutes % 60} min" else "$totalMinutes min"
}

/** Replaces the whole app once the demo hour is used up. No way forward except reinstalling. */
@Composable
fun DemoExpiredScreen() {
    val activity = LocalContext.current as? Activity
    val exit = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { exit.requestFocus() } }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF05090E)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.widthIn(max = 560.dp).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("VERSIÓN DEMO", color = Color(0xFFEF5350), fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
            Text(
                "La demo ha finalizado",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                "Se agotó el tiempo de prueba de esta versión y la sesión fue desconectada. " +
                    "Para conseguir la versión completa, contactá a tu proveedor.",
                color = Color(0xFFB0B8C2),
                fontSize = 16.sp,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = { activity?.finishAndRemoveTask() },
                modifier = Modifier.padding(top = 10.dp).focusRequester(exit)
            ) { Text("Salir") }
        }
    }
}
