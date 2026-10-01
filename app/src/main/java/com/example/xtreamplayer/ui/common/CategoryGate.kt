package com.example.xtreamplayer.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
 * Same rule as the classic skin's GatedCategoryFlyout, for skins that open
 * categories from their own lists instead of the flyout: opening a category
 * whose name reads as adult content asks for the parental PIN first (when
 * one is set), with the shared 30-minute grace period.
 */
@Composable
fun rememberCategoryGate(categories: List<Category>?, onOpen: (Category) -> Unit): (Category) -> Unit {
    val settingsRepository = rememberSettingsRepository()
    val settings by settingsRepository.settingsFlow.collectAsState(initial = AppSettingsState())
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Category?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    val wrongPinMessage = stringResource(R.string.pin_wrong)

    LaunchedEffect(categories) { categories?.let { AdultCategoryRegistry.register(it) } }

    pending?.let { category ->
        PinPromptDialog(
            title = category.categoryName,
            error = pinError,
            onSubmit = { pin ->
                scope.launch {
                    if (settingsRepository.verifyPin(pin)) {
                        PinGraceState.markVerified()
                        pending = null
                        onOpen(category)
                    } else {
                        pinError = wrongPinMessage
                    }
                }
            },
            onDismiss = { pending = null }
        )
    }

    return { category ->
        if (settings.pinEnabled && isAdultCategory(category.categoryName) && !PinGraceState.isValid()) {
            pinError = null
            pending = category
        } else {
            onOpen(category)
        }
    }
}
