package lu.fisch.canze.ui.components.widgets

import kotlin.math.max

/** A graph of one value per field (cell voltages, module temperatures …), the scale on the left. */
internal object PlotterGeometry {
    /** The plotted points (whole pixels inside the graph) and the lowest and highest value. */
    data class Plot(val points: List<Point>, val min: Double, val max: Double)

    /** The graph right of the scale labels and their ticks. */
    fun graphWidth(width: Int, min: Int, max: Int, metrics: TextMetrics): Int =
        width - max(metrics.width(min.toString(), SCALE_SIZE), metrics.width(max.toString(), SCALE_SIZE)) - SCALE_SPACE

    /** The space of the second axis on the right: none when both of its ends are -1. */
    fun altSpace(minAlt: Int, maxAlt: Int, metrics: TextMetrics): Int = if (minAlt == -1 && maxAlt == -1) {
        0
    } else {
        max(metrics.width(minAlt.toString(), SCALE_SIZE), metrics.width(maxAlt.toString(), SCALE_SIZE)) + SCALE_SPACE
    }

    /**
     * The points of [values] spread over [graphWidth], each in the middle of its slot. As always, a
     * point is plotted above the lowest value so far (not above [min]): the first value lies on the
     * bottom line and the graph shows the spread.
     */
    fun plot(values: List<Double?>, graphWidth: Int, height: Int, min: Int, max: Int): Plot {
        val w = graphWidth.toDouble() / values.size
        val h = height.toDouble() / (max - min)
        var lowest = values.firstOrNull() ?: Double.NaN
        var highest = lowest
        val points = values.mapIndexed { i, value ->
            val v = value ?: Double.NaN
            if (v < lowest) lowest = v
            if (v > highest) highest = v
            Point((w / 2 + i * w).toInt(), (height - (v - lowest) * h).toInt())
        }
        return Plot(points, lowest, highest)
    }

    const val TEXT_SIZE = 20f

    /** Space between the scale labels and the graph: the major ticks and a gap. */
    const val SCALE_SPACE = 20

    /** Gap of the title and the min / max texts to the graph frame. */
    const val TEXT_INSET = 8

    /** Line spacing below the text height of the min / max texts and of the title. */
    const val TEXT_SPACING = 4
}
