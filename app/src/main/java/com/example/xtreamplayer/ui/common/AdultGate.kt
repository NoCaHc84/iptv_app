package com.example.xtreamplayer.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.model.Category
import kotlinx.coroutines.launch

/**
 * Category ids known to hold adult content, so any playback entry point
 * (guide, dashboard, favorites, recently-added...) can tell without a fresh
 * API call. Populated as Live/VOD/Series categories load anywhere in the app
 * (see [GatedCategoryFlyout] and the Home startup prefetch), since the
 * Xtream API itself has no such flag.
 */
object AdultCategoryRegistry {
    private val adultIds = mutableSetOf<String>()

    fun register(categories: List<Category>) {
        categories.forEach { category ->
            if (isAdultCategory(category.categoryName)) {
                adultIds.add(category.categoryId)
            } else {
                adultIds.remove(category.categoryId)
            }
        }
    }

    fun isAdultId(categoryId: String?): Boolean = categoryId != null && categoryId in adultIds
}

/** True if either the known category or the item's own name reads as adult content. */
fun isAdultStream(categoryId: String?, name: String): Boolean =
    AdultCategoryRegistry.isAdultId(categoryId) || isAdultCategory(name)

/**
 * Wraps any (title, url) play action so that, whenever the target is adult
 * content (by category or by name) and a PIN is configured, playback is held
 * behind [PinPromptDialog] first — no matter which screen triggers it
 * (guide, dashboard, favorites, recently-added, etc.), not just the
 * category-folder flyout.
 */
@Composable
fun rememberGatedPlay(onPlay: (title: String, url: String) -> Unit): (categoryId: String?, title: String, url: String) -> Unit {
    val settingsRepository = rememberSettingsRepository()
    val settings by settingsRepository.settingsFlow.collectAsState(initial = AppSettingsState())
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    val wrongPinMessage = stringResource(R.string.pin_wrong)

    pending?.let { (title, url) ->
        PinPromptDialog(
            title = title,
            error = pinError,
            onSubmit = { pin ->
                scope.launch {
                    if (settingsRepository.verifyPin(pin)) {
                        PinGraceState.markVerified()
                        pending = null
                        onPlay(title, url)
                    } else {
                        pinError = wrongPinMessage
                    }
                }
            },
            onDismiss = { pending = null }
        )
    }

    return { categoryId, title, url ->
        if (settings.pinEnabled && isAdultStream(categoryId, title) && !PinGraceState.isValid()) {
            pinError = null
            pending = title to url
        } else {
            onPlay(title, url)
        }
    }
}
