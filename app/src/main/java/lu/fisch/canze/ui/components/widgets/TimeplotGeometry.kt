package lu.fisch.canze.ui.components.widgets

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import lu.fisch.canze.classes.TimePoint

/** The options of a time plot field (`{'sid':'alt,dot'}`). */
internal class SeriesOptions(raw: String?) {
    /** Plotted on the second axis (right). */
    val alt: Boolean = raw?.contains("alt") == true

    /** A dot per point: also without options. */
    val dot: Boolean = raw.isNullOrEmpty() || raw.contains("dot")

    /** Filled down to the zero line. */
    val full: Boolean = raw?.contains("full") == true

    /** Filled down to the zero line with the gradient of the colour ranges. */
    val gradient: Boolean = raw?.contains("gradient") == true

    /** `colorline[y]`: all points at the height of y, coloured by their values (parsed when first needed). */
    val colorLine: Double? by lazy {
        raw?.takeIf { it.isNotEmpty() && it.contains(COLOR_LINE) }?.let { option ->
            val from = option.indexOf(COLOR_LINE) + COLOR_LINE.length + 1
            option.substring(minOf(from, option.length)).takeWhile { it != ']' }.toDouble()
        }
    }

    private companion object {
        const val COLOR_LINE = "colorline"
    }
}

/** One thing a time plot draws for its points. */
internal sealed interface PlotMark {
    val color: Color

    /** A dot of 5 × 5 px at ([x], [y]). */
    data class Dot(val x: Int, val y: Int, override val color: Color) : PlotMark

    data class Line(val segment: Segment, override val color: Color) : PlotMark

    /** The area below a segment down to the zero line, plain or with the [gradient] of the colour ranges. */
    data class Area(val points: List<Point>, override val color: Color, val gradient: Boolean) : PlotMark
}

/**
 * Where a time plot draws: the box at ([x], [y]) [width] wide, the graph [graphWidth] × [graphHeight]
 * left of the second axis ([altSpace] wide), its values [min]..[max] (second axis from [minAlt] to
 * [realMaxAlt]) and [timeScale] seconds per pixel.
 */
internal data class PlotFrame(
    val x: Int,
    val y: Int,
    val width: Int,
    val graphWidth: Int,
    val altSpace: Int,
    val graphHeight: Int,
    val min: Int,
    val max: Int,
    val minAlt: Int,
    val realMaxAlt: Double,
    val timeScale: Int,
) {
    /** Left edge of the graph. */
    val left: Int get() = x + width - graphWidth - altSpace

    private val h: Double get() = graphHeight.toDouble() / (max - min)
    private val hAlt: Double get() = graphHeight.toDouble() / (realMaxAlt - minAlt)

    fun mainY(value: Double): Double = graphHeight - (value - min) * h

    fun altY(value: Double): Double = graphHeight - (value - minAlt) * hAlt
}

/** The time plot: values over time, newest on the right (backward) or oldest on the left (forward). */
internal object TimeplotGeometry {
    /** The graph size: right of the scale labels, left of the second axis, above the time axis. */
    data class Layout(val graphWidth: Int, val altSpace: Int, val graphHeight: Int)

    /** [timeText] is the current time as "HH:mm:ss" (its height sizes the time axis). */
    fun layout(
        width: Int,
        height: Int,
        min: Int,
        max: Int,
        minAlt: Int,
        maxAlt: Int,
        timeText: String,
        metrics: TextMetrics,
        majorTicks: Int = 0,
        labelSize: Float = SCALE_SIZE,
    ): Layout {
        val altSpace = if (minAlt == 0 && maxAlt == 0) {
            0
        } else {
            PlotterGeometry.labelWidth(minAlt, maxAlt, 0, metrics, labelSize) + PlotterGeometry.SCALE_SPACE
        }
        val graphWidth = PlotterGeometry.graphWidth(width, min, max, metrics, majorTicks, labelSize) - altSpace
        return Layout(graphWidth, altSpace, height - metrics.height(timeText, SCALE_SIZE) - TIME_AXIS_SPACE)
    }

    /** The ticks of the value axis, the step of the second axis labels and its real maximum (whole label steps). */
    data class Scale(val ticks: List<ScaleTick>, val altStep: Int, val realMaxAlt: Double)

    fun scale(minorTicks: Int, majorTicks: Int, min: Int, max: Int, minAlt: Int, maxAlt: Int, graphHeight: Int): Scale {
        if (minorTicks <= 0 && majorTicks <= 0) return Scale(emptyList(), 0, maxAlt.toDouble())
        val unit = WidgetScale.tickUnit(minorTicks, majorTicks)
        val intervals = (max - min) / unit.toDouble()
        val accel = graphHeight.toDouble() / intervals
        val ticks = WidgetScale.ticks(minorTicks, majorTicks, graphHeight.toDouble(), -accel) { it >= 0 }
        val altStep = Math.round((maxAlt - minAlt).toDouble() / (max - min) * majorTicks)
        val altTicks = altStep / (majorTicks.toDouble() / unit)
        return Scale(ticks, altStep.toInt(), intervals * altTicks + minAlt)
    }

    /**
     * The newest (backward) or oldest (forward) second of all fields, from [nowSeconds] on. A field
     * without points stops the search where it is: [GridStart.complete] is false then.
     */
    data class GridStart(val seconds: Long, val complete: Boolean)

    fun gridStart(series: List<List<TimePoint?>?>, backward: Boolean, nowSeconds: Long): GridStart {
        fun edge(points: List<TimePoint?>?): Long? = (if (backward) points?.lastOrNull() else points?.firstOrNull())?.date?.div(MILLIS)
        var start = nowSeconds
        // the first field sets the start, all of them (again from the first) move it
        val edges = sequenceOf(series.firstOrNull()) + series.asSequence()
        for ((i, points) in edges.withIndex()) {
            val date = edge(points) ?: return GridStart(start, complete = false)
            if (i == 0 || (if (backward) date > start else date < start)) start = date
        }
        return GridStart(start, complete = true)
    }

    /**
     * The x of the vertical lines every [interval] seconds: from the right edge back to the left one
     * aligned to [start] (backward), or from the left edge on ([forward]). None without an interval.
     */
    fun timeLines(start: Long, interval: Int, width: Int, graphWidth: Int, altSpace: Int, forward: Boolean): List<Long> {
        if (interval <= 0) return emptyList()
        val lines = ArrayList<Long>()
        if (forward) {
            var x = (width - graphWidth - altSpace).toLong()
            while (x < width - altSpace) {
                lines += x
                x += interval
            }
        } else {
            var x = width - (start % interval) - altSpace
            while (x >= width - graphWidth - altSpace) {
                lines += x
                x -= interval
            }
        }
        return lines
    }

    /** The time of the axis labels: the newest point or now (backward), the oldest point or now (forward). */
    fun axisStart(series: List<List<TimePoint?>?>, backward: Boolean, nowMillis: Long): Long {
        val dates = series.mapNotNull { (if (backward) it?.lastOrNull() else it?.firstOrNull())?.date }
        return if (backward) dates.fold(nowMillis) { a, b -> max(a, b) } else dates.fold(nowMillis) { a, b -> minOf(a, b) }
    }

    /** The time of the [index]th axis line (from the start) in milliseconds. */
    fun axisTime(axisStart: Long, interval: Int, timeScale: Int, index: Int, backward: Boolean): Long = if (backward) {
        axisStart - (axisStart % interval) * timeScale - interval * index * timeScale * MILLIS.toInt()
    } else {
        axisStart + (interval * index * timeScale * MILLIS.toInt())
    }

    /** Every 5th axis line (per time scale) is long and labelled. */
    fun isLabelledAxisLine(index: Int, timeScale: Int): Boolean = index % (LABEL_EVERY * timeScale) == 0

    private const val MILLIS = 1000L
    private const val LABEL_EVERY = 5

    /** Space of the time axis below the graph besides the time text. */
    private const val TIME_AXIS_SPACE = 15
}

/** The dots, lines and areas a time plot draws for the points of one field. */
internal object TimeplotMarks {
    /**
     * The dots, lines and areas of one field, newest first when [backward] (points older than the
     * graph are dropped), oldest first otherwise (points beyond the graph are skipped).
     */
    fun marks(
        points: List<TimePoint?>,
        options: SeriesOptions,
        frame: PlotFrame,
        startSeconds: Long,
        backward: Boolean,
        colorOf: (Double) -> Color,
    ): List<PlotMark> = if (backward) {
        backwardMarks(points, options, frame, startSeconds, colorOf)
    } else {
        forwardMarks(points, options, frame, startSeconds, colorOf)
    }

    private fun backwardMarks(
        points: List<TimePoint?>,
        options: SeriesOptions,
        frame: PlotFrame,
        startSeconds: Long,
        colorOf: (Double) -> Color,
    ): List<PlotMark> {
        val series = SeriesMarks(options, frame, colorOf)
        val remaining = ArrayList(points)
        val maxTime = startSeconds * MILLIS
        for (i in remaining.indices.reversed()) {
            val tp = remaining.getOrNull(i)?.takeIf(::isPlottable) ?: continue
            val mx = frame.graphWidth - ((maxTime - tp.date) / frame.timeScale / MILLIS_DOUBLE)
            if (mx < 0) {
                // older than the graph
                remaining.removeAt(i)
            } else {
                val value = options.colorLine ?: tp.value
                val my = if (options.alt) frame.altY(value) else frame.mainY(value)
                val connect = i < remaining.size - 1
                series.add(tp.value, mx, my, connect, gradientAllowed = connect && remaining[i + 1] != null)
            }
        }
        return series.marks
    }

    private fun forwardMarks(
        points: List<TimePoint?>,
        options: SeriesOptions,
        frame: PlotFrame,
        startSeconds: Long,
        colorOf: (Double) -> Color,
    ): List<PlotMark> {
        val series = SeriesMarks(options, frame, colorOf)
        val minTime = startSeconds * MILLIS
        for ((i, point) in points.withIndex()) {
            val tp = point?.takeIf(::isPlottable) ?: continue
            val mx = (tp.date - minTime) / frame.timeScale / MILLIS_DOUBLE
            // points beyond the graph are skipped, not dropped
            if (mx <= frame.graphWidth) {
                // the second axis wins over a colour line here
                val my = if (options.alt) frame.altY(tp.value) else frame.mainY(options.colorLine ?: tp.value)
                series.add(tp.value, mx, my, connect = i > 0, gradientAllowed = true)
            }
        }
        return series.marks
    }

    /** A point with a known value and time. */
    private fun isPlottable(point: TimePoint): Boolean = !point.value.isNaN() && point.date != 0L

    /** The marks of one field, point by point, each connected to the previous one. */
    private class SeriesMarks(private val options: SeriesOptions, private val frame: PlotFrame, private val colorOf: (Double) -> Color) {
        val marks = ArrayList<PlotMark>()
        private var lastX = Double.NaN
        private var lastY = Double.NaN

        /** The point of [value] at ([mx], [my]) in the graph, [connect]ed to the last one (unless at the origin). */
        fun add(value: Double, mx: Double, my: Double, connect: Boolean, gradientAllowed: Boolean) {
            val color = colorOf(value)
            if (options.dot) marks += PlotMark.Dot(frame.left + mx.toInt() - DOT_RADIUS, frame.y + my.toInt() - DOT_RADIUS, color)
            if (connect && (mx != 0.0 || my != 0.0)) segment(mx, my, color, gradientAllowed)?.let { marks += it }
            lastX = mx
            lastY = my
        }

        /** The connection from the last point to ([mx], [my]): an area down to the zero line or a line. */
        private fun segment(mx: Double, my: Double, color: Color, gradientAllowed: Boolean): PlotMark? {
            val filled = options.full || options.gradient
            val gradient = !options.full
            return when {
                filled && gradient && !gradientAllowed -> null
                filled && (isErrorPoint(lastX, lastY) || isErrorPoint(mx, my)) -> null
                filled -> PlotMark.Area(area(mx, my), color, gradient)
                isErrorPoint(mx, my) -> null
                else -> PlotMark.Line(Segment(frame.left + lastX.toInt(), frame.y + lastY.toInt(), frame.left + mx.toInt(), frame.y + my.toInt()), color)
            }
        }

        /** The area below the segment to ([mx], [my]) down to the zero line. */
        private fun area(mx: Double, my: Double): List<Point> {
            val zy = if (options.alt) frame.altY(0.0) else frame.mainY(0.0)
            val left = frame.left
            val y = frame.y
            return listOf(
                Point(left + lastX.toInt(), y + lastY.toInt()),
                Point(left + mx.toInt(), y + my.toInt()),
                Point(left + mx.toInt(), (y + zy).toInt()),
                Point(left + lastX.toInt(), (y + zy).toInt()),
            )
        }
    }

    /** Unknown or (nearly) the origin: drawing to it made triangles. */
    fun isErrorPoint(x: Double, y: Double): Boolean = x.isNaN() || y.isNaN() || (x in -MAX_DELTA..MAX_DELTA && y in -MAX_DELTA..MAX_DELTA)

    private const val DOT_RADIUS = 2
    const val DOT_SIZE = 2 * DOT_RADIUS + 1
    private const val MAX_DELTA = 2.0
    private const val MILLIS = 1000L
    private const val MILLIS_DOUBLE = 1000.0
}
