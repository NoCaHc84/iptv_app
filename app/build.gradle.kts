import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.example.xtreamplayer"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.xtreamplayer"
        // 21 is Compose's own floor. androidx.media3:media3-exoplayer-hls
        // (and Media3/ExoPlayer in general, per Google's own supported-devices
        // table) only supports 23+, so below that this app never touches
        // Media3 at all — PlayerScreen/LiveChannelPreview/MiniPlayerOverlay
        // branch on Build.VERSION.SDK_INT and use a libVLC-based playback
        // path instead (see VlcPlayerScreen.kt), which VideoLAN's own libvlc
        // 3.x line still supports well below 21. The manifest's
        // tools:overrideLibrary for media3-exoplayer-hls is what lets this
        // minSdk coexist with that library's own declared floor of 23.
        minSdk = 21
        targetSdk = 34
        versionCode = 2
        versionName = "1.0.1"
    }

    // Release key lives in /keystore (git-ignored — the repo is public).
    // Every published update must be signed with this same key, or users
    // would have to uninstall to update; also bump versionCode each time.
    val keystoreProps = Properties().apply {
        val file = rootProject.file("keystore/keystore.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }
    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // "full" is the real app (unchanged applicationId/name) — "demo" is a
    // separate installable copy, same code, for showing to a prospective
    // buyer/client without handing over unrestricted use: a big "VERSIÓN
    // DEMO" watermark, and one hour of total use (DEMO_TOTAL_USAGE_SECONDS,
    // see DemoTrial) after which the app logs out and locks for good until
    // it's reinstalled. DEMO_PLAYBACK_LIMIT_SECONDS is an optional extra
    // per-player cut (0 = off; see PlayerScreen).
    //
    // "skin" picks the whole UI layer on top of the shared data/player code
    // in src/main: "classic" is the original NXP interface (unchanged
    // applicationId), "kodi" is v2 — a Kodi/Estuary-style 10-foot UI that
    // installs side by side with v1 (".v2" suffix). Each skin provides its
    // own SkinRoot (src/<skin>/java/.../SkinRoot.kt) that MainActivity calls.
    flavorDimensions += listOf("skin", "distribution")
    productFlavors {
        create("classic") {
            dimension = "skin"
        }
        create("kodi") {
            dimension = "skin"
            applicationIdSuffix = ".v2"
            versionName = "2.0.1"
        }
        // v3 — card-dashboard style in the spirit of IPTV Smarters
        // ("NXP 3", ".v3" suffix, installs alongside v1 and v2).
        create("smarters") {
            dimension = "skin"
            applicationIdSuffix = ".v3"
            versionName = "3.0.1"
        }
        // v4 — dark purple "streaming hub" look (clock/logo/tabs top bar,
        // utility rail, big live preview over a grouped channel list),
        // ("NXP 4", ".v4" suffix, installs alongside v1/v2/v3).
        create("nova") {
            dimension = "skin"
            applicationIdSuffix = ".v4"
            versionName = "4.0.1"
        }
        // v5 — warm "cinema" look: black background, gold accent, a single
        // custom top bar (logo/tabs/search/favorites/settings/logout) over
        // the existing shared Dashboard/Live/Vod/Series/Favorites screens
        // ("NXP 5", ".v5" suffix, installs alongside v1/v2/v3/v4).
        create("cinema") {
            dimension = "skin"
            applicationIdSuffix = ".v5"
            versionName = "5.0.1"
        }
        create("full") {
            dimension = "distribution"
            buildConfigField("boolean", "IS_DEMO_BUILD", "false")
            buildConfigField("int", "DEMO_PLAYBACK_LIMIT_SECONDS", "0")
            buildConfigField("int", "DEMO_TOTAL_USAGE_SECONDS", "0")
        }
        create("demo") {
            dimension = "distribution"
            applicationIdSuffix = ".demo"
            versionNameSuffix = "-demo"
            buildConfigField("boolean", "IS_DEMO_BUILD", "true")
            buildConfigField("int", "DEMO_PLAYBACK_LIMIT_SECONDS", "0")
            buildConfigField("int", "DEMO_TOTAL_USAGE_SECONDS", "3600")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // Core / Compose
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.core:core-splashscreen:1.0.1")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Networking
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-kotlinx-serialization:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")

    // Persistence (saved login sessions)
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Image loading
    implementation("io.coil-kt:coil-compose:2.6.0")

    // Media playback (ExoPlayer / Media3) — handles live HLS/TS streams
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.11.1")

    // FFmpeg software decoders for Media3: a lot of Xtream panels send
    // AC3/EAC3 audio, and plenty of Android devices either lack a hardware
    // decoder for it or only have a passthrough-only one that stays silent
    // without an HDMI AV receiver attached. This extension gives ExoPlayer a
    // real decode path so audio doesn't silently drop on those streams.
    implementation("io.github.anilbeesetti:nextlib-media3ext:1.11.1-0.19.0")

    // Playback engine for devices below API 23, where Media3/ExoPlayer itself
    // isn't supported (see the minSdk comment above) — VLC 3.x's native
    // decoders/demuxers cover much older Android than Media3 does, at the
    // cost of a separate, simpler playback path (VlcPlayerScreen.kt) instead
    // of sharing all of PlayerScreen's Media3-based UI.
    implementation("org.videolan.android:libvlc-all:3.7.6")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.06.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
