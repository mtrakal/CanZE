package lu.fisch.canze.ui.components.widgets

import lu.fisch.canze.widgets.Label

/** The value of a [Label]: as big as it fits into 90 % of the box, centred. */
internal object LabelGeometry {
    /** The first text size from 10 px on at which [text] no longer fits (as the widget always measured it). */
    fun valueSize(text: String, width: Int, height: Int, metrics: TextMetrics): Int {
        var size = MIN_VALUE_SIZE
        while (metrics.height(text, size.toFloat()) < height * FILL && metrics.width(text, size.toFloat()) < width * FILL) size++
        return size
    }

    /** Where the value text of a box at ([x], [y]) starts. */
    fun valueOrigin(text: String, x: Int, y: Int, width: Int, height: Int, size: Int, metrics: TextMetrics): Point {
        val tw = metrics.width(text, size.toFloat())
        val th = metrics.height(text, size.toFloat())
        return Point(x + width / 2 - tw / 2, y + height / 2 + th / 2)
    }

    /** Baseline of the title, [TITLE_INSET] inside the top left corner. */
    fun titleOrigin(title: String, x: Int, y: Int, metrics: TextMetrics): Point =
        Point(x + TITLE_INSET, y + metrics.height(title, TITLE_SIZE) + TITLE_INSET)

    const val TITLE_SIZE = 20f
    private const val TITLE_INSET = 8
    private const val MIN_VALUE_SIZE = 10
    private const val FILL = 0.9
}
