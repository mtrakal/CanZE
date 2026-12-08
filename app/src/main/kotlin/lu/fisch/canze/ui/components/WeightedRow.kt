package lu.fisch.canze.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * A horizontal `LinearLayout` / `TableRow` whose children have `wrap_content` widths and
 * `layout_weight`s: each child gets its natural (max intrinsic) width plus a share of the space
 * left, by [weights] (one per child). This is not Compose's `Row` + `weight`, which ignores the
 * natural widths – e.g. a spinner next to buttons ends up wider than the buttons, as today.
 *
 * Children are centred vertically and as high as the highest one is.
 */
@Composable
fun WeightedRow(weights: List<Float>, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        require(measurables.size == weights.size) { "one weight per child" }
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else measurables.sumOf { it.maxIntrinsicWidth(Constraints.Infinity) }
        val natural = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val extra = width - natural.sum()
        val total = weights.sum().takeIf { it > 0f } ?: 1f
        val widths = IntArray(natural.size)
        var used = 0
        for (i in natural.indices) {
            widths[i] = if (i == natural.lastIndex) {
                width - used
            } else {
                (natural[i] + extra * weights[i] / total).roundToInt()
            }.coerceAtLeast(0)
            used += widths[i]
        }
        val first = measurables.mapIndexed { i, m ->
            m.measure(Constraints.fixedWidth(widths[i]).copy(minHeight = 0, maxHeight = constraints.maxHeight))
        }
        val height = maxOf(first.maxOfOrNull { it.height } ?: 0, constraints.minHeight)
        layout(width, height) {
            var x = 0
            for (placeable in first) {
                placeable.place(x, (height - placeable.height) / 2)
                x += placeable.width
            }
        }
    }
}

@PreviewAll
@Composable
private fun WeightedRowPreview() = CanzePreview {
    WeightedRow(listOf(1f, 1f)) {
        ViewText("A longer text")
        CanzeButton("Go", onClick = {})
    }
}
