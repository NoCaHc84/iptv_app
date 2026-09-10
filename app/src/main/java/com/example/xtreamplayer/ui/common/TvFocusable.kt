package com.example.xtreamplayer.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Replaces a plain `Modifier.clickable { onClick() }` on list rows/buttons
 * with one that also shows a clear highlight while focused — the default
 * ripple only reacts to presses, so without this a D-pad-focused row on TV
 * gives no visual feedback at all until the user presses select.
 */
@Composable
fun Modifier.tvFocusableClickable(shape: Shape = RectangleShape, onClick: () -> Unit): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val accent = MaterialTheme.colorScheme.primary
    return this
        .clip(shape)
        .background(if (isFocused) accent.copy(alpha = 0.16f) else Color.Transparent, shape)
        .then(if (isFocused) Modifier.border(1.5.dp, accent, shape) else Modifier)
        .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
}
