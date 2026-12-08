package lu.fisch.canze.ui.components.widgets

/**
 * One step of a widget scale at [position] (pixels of a bar or graph, degrees of a dial): a minor
 * tick, and when [majorIndex] is set also a major tick with the label `first + majorIndex × step`.
 */
internal data class ScaleTick(val position: Double, val majorIndex: Int?)

/** The tick loops all widgets share. */
internal object WidgetScale {
    /** The distance of two ticks in values: the minor ticks, or the major ones without minor ticks. */
    fun tickUnit(minorTicks: Int, majorTicks: Int): Int = if (minorTicks == 0) majorTicks else minorTicks

    /**
     * Steps from [start] by [step] while [inRange]; every step whose sum of minor ticks is a
     * multiple of [majorTicks] is a major one. A step of 0 (no range) gives the first tick only.
     */
    fun ticks(minorTicks: Int, majorTicks: Int, start: Double, step: Double, inRange: (Double) -> Boolean): List<ScaleTick> {
        val ticks = ArrayList<ScaleTick>()
        var majors = 0
        var sum = 0
        var position = start
        while (inRange(position)) {
            val major = majorTicks != 0 && sum % majorTicks == 0
            ticks += ScaleTick(position, if (major) majors++ else null)
            sum += minorTicks
            if (step == 0.0 || step.isNaN()) break
            position += step
        }
        return ticks
    }

    /** The vertical scale of a bar or graph [length] pixels high: from the bottom ([min]) up to 0 ([max]). */
    fun vertical(minorTicks: Int, majorTicks: Int, min: Int, max: Int, length: Double): List<ScaleTick> {
        val accel = length / ((max - min) / tickUnit(minorTicks, majorTicks).toDouble())
        return ticks(minorTicks, majorTicks, length, -accel) { it >= 0 }
    }

    /**
     * Baseline start of a label of a vertical scale ending at [right] ([y] the top, [length] its
     * height): 16 px left of it, sliding from above its tick at the bottom to below it at the top.
     */
    fun labelOrigin(textWidth: Int, textHeight: Int, right: Int, y: Int, position: Double, length: Int): Point =
        Point((right - LABEL_GAP - textWidth.toDouble()).toInt(), labelBaseline(textHeight, y, position, length))

    /** The baseline of a scale label: from its tick at the bottom to a text height below it at the top. */
    fun labelBaseline(textHeight: Int, y: Int, position: Double, length: Int): Int = (y + position + textHeight * (1 - position / length)).toInt()

    const val MINOR_TICK = 5
    const val MAJOR_TICK = 10
    const val LABEL_GAP = 16
}
