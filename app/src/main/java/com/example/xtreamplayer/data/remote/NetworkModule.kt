package com.example.xtreamplayer.data.remote

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Manual DI holder for the Retrofit/OkHttp singletons. Kept intentionally
 * simple (no Hilt/Koin) so the sample stays easy to read end to end.
 */
object NetworkModule {

    // A lot of resold/anti-leech Xtream panels whitelist known player
    // User-Agents (VLC chief among them) and silently reject or redirect
    // anything else — including a bare client library UA like OkHttp's own
    // default ("okhttp/4.x"), which looks to the panel like a scraper, not a
    // player. Masquerading as VLC (the single most universally whitelisted
    // IPTV client) fixes panels that work in third-party apps but not here,
    // without needing anything panel-specific.
    private const val USER_AGENT = "VLC/3.0.20 LibVLC/3.0.20"

    private val userAgentInterceptor = okhttp3.Interceptor { chain ->
        chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
    }

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    // Some resold/multi-reseller-chain Xtream panels take a long time to
    // answer player_api.php — the panel itself may re-validate the account
    // against an upstream provider on every login instead of just checking
    // its own DB. A user hit "el servidor tardó demasiado" on a panel that
    // logs in fine (just slowly) in another player, so the old 15s/20s here
    // was too tight for a slow-but-working panel, not just a dead one.
    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(userAgentInterceptor)
        .addInterceptor(loggingInterceptor)
        .build()

    // Live/VOD playback holds long-lived streaming connections. The read
    // timeout is per read, not per stream, so a healthy stream that keeps
    // delivering data is never cut — but a panel that stops sending without
    // closing the socket (the classic "frozen channel") now fails after 30 s
    // instead of hanging forever, and the player's retry logic reconnects.
    // It used to be 0 (infinite), which made those stalls unrecoverable.
    val mediaOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor(userAgentInterceptor)
        .build()

    // Retrofit requires a base URL even though every call overrides it with
    // a full @Url, since the real host is only known once the user logs in.
    private const val PLACEHOLDER_BASE_URL = "http://localhost/"

    val xtreamApi: XtreamApi by lazy {
        Retrofit.Builder()
            .baseUrl(PLACEHOLDER_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(XtreamApi::class.java)
    }
}
