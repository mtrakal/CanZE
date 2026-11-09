package lu.fisch.canze.ui.components.widgets

import kotlin.math.max
import kotlin.math.min
import lu.fisch.canze.widgets.Bar

/** The vertical bars: scale on the left, the bar on the right, the title turned along the left edge. */
internal object BarGeometry {
    /** The filled part of a bar: [top] and [height] in pixels. */
    data class Fill(val top: Int, val height: Int)

    /** The bar right of the scale labels, their ticks and the turned title (scale text size). */
    fun barWidth(width: Int, min: Int, max: Int, title: String, metrics: TextMetrics): Int =
        width - max(metrics.width(min.toString(), SCALE_SIZE), metrics.width(max.toString(), SCALE_SIZE)) - SCALE_SPACE -
            metrics.height(title, SCALE_SIZE) - TITLE_SPACE

    /**
     * The fill of a [Bar] at [value] (negated when [inverted]) clamped to [min]..[max]; with a negative
     * minimum it grows from the zero line up or down.
     */
    fun fill(value: Int, min: Int, max: Int, y: Int, height: Int, inverted: Boolean): Fill {
        val v = if (inverted) -value else value
        val clamped = when {
            v < min -> min
            v > max -> max
            else -> v
        }
        var fillHeight = ((clamped - min) / (max - min).toDouble() * (height - 1)).toInt()
        var top = y + height - fillHeight
        if (min < 0) {
            val zero = ((0 - min) / (max - min).toDouble() * (height - 1)).toInt()
            top = y + zero
            if (v > 0) {
                fillHeight = zero - (height - fillHeight)
                top -= fillHeight
            } else {
                fillHeight = zero - fillHeight
            }
        }
        return Fill(top, fillHeight)
    }

    /** The value text: a seventh of the width, at most 40 px. */
    fun valueSize(width: Int): Float = min(width / VALUE_WIDTH_PARTS, MAX_VALUE_SIZE).toFloat()

    const val TITLE_SIZE = 16f

    /** Space between the labels and the bar: the major ticks and a gap. */
    private const val SCALE_SPACE = 20
    private const val TITLE_SPACE = 4
    private const val VALUE_WIDTH_PARTS = 7
    private const val MAX_VALUE_SIZE = 40
}
