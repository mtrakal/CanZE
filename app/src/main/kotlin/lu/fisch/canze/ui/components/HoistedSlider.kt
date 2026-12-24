package lu.fisch.canze.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * A Material slider whose value lives in the caller (the screen state): [value] is shown, a drag
 * reports the new value to [onValueChange]. The [SliderState] follows [value], also when the caller
 * changes it (a reset button).
 */
@Composable
fun HoistedSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
) {
    val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
    state.value = value
    Slider(state = state, onValueChange = onValueChange, modifier = modifier)
}

@PreviewAll
@Composable
private fun HoistedSliderPreview() = CanzePreview {
    Column {
        HoistedSlider(0.3f, {})
        HoistedSlider(40f, {}, valueRange = 10f..100f, steps = 8)
    }
}
