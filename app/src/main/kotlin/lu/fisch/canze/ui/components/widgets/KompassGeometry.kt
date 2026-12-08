package lu.fisch.canze.ui.components.widgets

import kotlin.math.min

internal object KompassGeometry {
    /** The ticks left of 0 (towards the minimum) and right of it, both starting at 0. */
    fun ticks(dial: DialGeometry, minorTicks: Int, majorTicks: Int, range: Int): Pair<List<ScaleTick>, List<ScaleTick>> {
        // integer division of the range, as before
        val accel = dial.dist / (range / WidgetScale.tickUnit(minorTicks, majorTicks))
        val middle = dial.rightEnd + dial.dist / 2
        val left = WidgetScale.ticks(minorTicks, majorTicks, middle, accel) { it <= dial.leftEnd }
        val right = WidgetScale.ticks(minorTicks, majorTicks, middle, -accel) { it >= dial.rightEnd }
        return left to right
    }

    /** The value text: a seventh of the width, at most 40 px. */
    fun valueSize(width: Int): Float = min(width / VALUE_WIDTH_PARTS, MAX_VALUE_SIZE).toFloat()

    const val TITLE_SIZE = 20f
    private const val VALUE_WIDTH_PARTS = 7
    private const val MAX_VALUE_SIZE = 40
}
