package com.example.xtreamplayer.ui.common

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration

/** True when running on an Android TV / leanback device, false for phones and tablets. */
fun Context.isTelevision(): Boolean {
    val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}
