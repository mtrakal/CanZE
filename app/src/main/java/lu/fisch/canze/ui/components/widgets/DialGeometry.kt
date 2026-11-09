package lu.fisch.canze.ui.components.widgets

import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A line between two whole pixel points. */
internal data class Segment(val x1: Int, val y1: Int, val x2: Int, val y2: Int)

/**
 * The dial of a Tacho or Kompass: an arc of [angle] degrees open at the bottom, as large as the box
 * at ([x], [y]) allows minus [padding]. Angles are degrees counter-clockwise from 3 o'clock.
 */
internal class DialGeometry(val angle: Double, padding: Int, x: Int, y: Int, width: Int, height: Int) {
    /** Half of the opening at the bottom. */
    val alpha: Double = (FULL_CIRCLE - angle) / 2.0

    /** Degrees the scale covers. */
    val dist: Double = FULL_CIRCLE - 2 * alpha

    val radius: Double = if (angle >= HALF_CIRCLE) {
        min(width / 2.0, height / (1 + sin(rad(QUARTER - alpha)))) - padding
    } else {
        min((width / 2) / cos(rad(QUARTER - angle / 2)), height.toDouble()) - padding
    }

    val center: Point = Point(x + width / 2, y + (radius + padding).toInt())

    /** Right end of the scale (its maximum). */
    val rightEnd: Double get() = -QUARTER + alpha

    /** Left end of the scale (its minimum). */
    val leftEnd: Double get() = FULL_CIRCLE - QUARTER - alpha

    /** The arc as a polyline in 2° steps, closed by a last chunk from the left arm. */
    fun arc(): List<Segment> {
        val segments = ArrayList<Segment>()
        var ax = xAt(rightEnd, radius)
        var ay = yAt(rightEnd, radius)
        var bx = 0.0
        var by = 0.0
        var i = rightEnd
        while (i <= leftEnd) {
            bx = xAt(i, radius)
            by = yAt(i, radius)
            segments += Segment(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())
            ax = bx
            ay = by
            i += ARC_STEP
        }
        segments += Segment(xAt(-QUARTER - alpha, radius).toInt(), yAt(-QUARTER - alpha, radius).toInt(), bx.toInt(), by.toInt())
        return segments
    }

    /** A tick at [degrees] from the arc [length] pixels inwards. */
    fun tick(degrees: Double, length: Int): Segment =
        Segment(xAt(degrees, radius).toInt(), yAt(degrees, radius).toInt(), xAt(degrees, radius - length).toInt(), yAt(degrees, radius - length).toInt())

    /** Baseline start of a scale label [labelWidth] × [labelHeight] at [degrees], inside the major ticks. */
    fun labelOrigin(degrees: Double, labelWidth: Int, labelHeight: Int): Point {
        val bx = xAt(degrees, radius - LABEL_INSET)
        val by = yAt(degrees, radius - LABEL_INSET)
        return Point((bx - (labelWidth / 2.0 + labelWidth / 2.0 * cos(rad(degrees)))).toInt(), (by + labelHeight / 2).toInt())
    }

    /** The needle direction of [value] (clockwise degrees from 3 o'clock, as the needle is drawn). */
    fun needleRotation(value: Int, min: Int, max: Int): Double = QUARTER + alpha + dist * (value - min) / (max - min)

    /** The needle polygon: centre, shoulder, tip, shoulder. */
    fun needle(rotation: Double): List<Point> {
        val length = radius - NEEDLE_SHORTER
        val pointer = radius * POINTER_FACTOR
        fun at(degrees: Double, r: Double) = Point((center.x + r * cos(rad(degrees))).toInt(), (center.y + r * sin(rad(degrees))).toInt())
        return listOf(
            center,
            at(rotation + NEEDLE_HALF_ANGLE, length - pointer),
            at(rotation, length),
            at(rotation - NEEDLE_HALF_ANGLE, length - pointer),
        )
    }

    private fun xAt(degrees: Double, r: Double): Double = center.x + r * cos(rad(degrees))

    private fun yAt(degrees: Double, r: Double): Double = center.y - r * sin(rad(degrees))

    companion object {
        const val MINOR_TICK = 6
        const val MAJOR_TICK = 12
        private const val LABEL_INSET = 24
        private const val NEEDLE_SHORTER = 45
        private const val POINTER_FACTOR = 0.1
        private const val NEEDLE_HALF_ANGLE = 5.0
        private const val ARC_STEP = 2.0
        private const val FULL_CIRCLE = 360.0
        private const val HALF_CIRCLE = 180.0
        private const val QUARTER = 90.0

        fun rad(degrees: Double): Double = degrees / HALF_CIRCLE * Math.PI
    }
}
