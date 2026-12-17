package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/**
 * A slider whose value belongs to the caller (the player's position, a page number): it shows [value] and reports every drag through
 * [onValueChange]. Material's own slider now keeps its value in a [SliderState]; this puts the caller's value in that state at each
 * composition, which is what the older `Slider(value, ...)` did itself.
 */
@Composable
fun ControlledSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val state = remember(valueRange) { SliderState(value = value, steps = 0, trackRange = valueRange) }
    state.value = value
    Slider(state = state, onValueChange = onValueChange, modifier = modifier, enabled = enabled, onValueChangeFinished = onValueChangeFinished)
}
