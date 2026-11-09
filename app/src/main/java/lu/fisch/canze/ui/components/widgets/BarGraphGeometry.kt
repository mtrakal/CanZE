package lu.fisch.canze.ui.components.widgets

import androidx.compose.ui.geometry.Offset

/** One short red mark per value, at its height in its slot. */
internal object BarGraphGeometry {
    /** The top left corners of the marks inside the graph (each [markWidth] wide, 2 px high). */
    fun marks(values: List<Double?>, graphWidth: Int, height: Int, min: Int, max: Int): List<Offset> {
        val w = graphWidth.toDouble() / values.size
        val h = height.toDouble() / (max - min)
        return values.mapIndexed { i, value ->
            val my = height - ((value ?: Double.NaN) - min) * h
            Offset((i * w).toInt().toFloat() + MARK_PADDING, my.toInt().toFloat())
        }
    }

    /** The width of a mark: its slot less the padding on both sides. */
    fun markWidth(valueCount: Int, graphWidth: Int): Float = (graphWidth.toDouble() / valueCount).toFloat() - 2 * MARK_PADDING

    const val MARK_HEIGHT = 2f
    private const val MARK_PADDING = 2
}
