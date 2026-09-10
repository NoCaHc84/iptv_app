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
 * Same [CategoryFlyout], except selecting a category whose name matches
 * [isAdultCategory] requires the parental PIN first (when one is set) —
 * the PIN is scoped to that case specifically rather than gating the whole
 * app, since that's the actual concern (keeping adult folders from opening
 * with a stray tap), not locking everything behind a PIN screen.
 */
@Composable
fun GatedCategoryFlyout(
    visible: Boolean,
    categories: UiState<List<Category>>,
    selectedCategoryId: String?,
    onSelectCategory: (Category) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val settingsRepository = rememberSettingsRepository()
    val settings by settingsRepository.settingsFlow.collectAsState(initial = AppSettingsState())
    val scope = rememberCoroutineScope()
    var pendingCategory by remember { mutableStateOf<Category?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    val wrongPinMessage = stringResource(R.string.pin_wrong)

    LaunchedEffect(categories) {
        (categories as? UiState.Success)?.data?.let { AdultCategoryRegistry.register(it) }
    }

    CategoryFlyout(
        visible = visible,
        categories = categories,
        selectedCategoryId = selectedCategoryId,
        onSelectCategory = { category ->
            if (settings.pinEnabled && isAdultCategory(category.categoryName) && !PinGraceState.isValid()) {
                pinError = null
                pendingCategory = category
            } else {
                onSelectCategory(category)
            }
        },
        onRetry = onRetry,
        onDismiss = onDismiss
    )

    pendingCategory?.let { category ->
        PinPromptDialog(
            title = category.categoryName,
            error = pinError,
            onSubmit = { pin ->
                scope.launch {
                    if (settingsRepository.verifyPin(pin)) {
                        PinGraceState.markVerified()
                        onSelectCategory(category)
                        pendingCategory = null
                    } else {
                        pinError = wrongPinMessage
                    }
                }
            },
            onDismiss = { pendingCategory = null }
        )
    }
}
