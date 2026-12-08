package lu.fisch.canze.ui.modern

import androidx.compose.ui.geometry.Offset
import kotlin.math.cos
import kotlin.math.sin

/** An arc on a circle: angles in Compose degrees (0 = 3 o'clock, clockwise positive). */
data class ArcSpan(val startAngle: Float, val sweepAngle: Float)

/**
 * Pure geometry of the power gauge: an open ring (260 degrees, open at the bottom)
 * with an inner disc whose chord closes the bottom.
 *
 * Power runs from [MIN_KW] (regeneration) to [MAX_KW] (consumption). Positive power
 * sweeps clockwise from [zeroAngle], negative power sweeps counter-clockwise.
 */
data class GaugeGeometry(val ringRadius: Float, val strokeWidth: Float, val center: Offset) {

    /** Radius of the inner disc: inside the ring stroke, minus a gap. */
    val discRadius: Float
        get() = ringRadius - strokeWidth / 2f - DISC_GAP

    /** Y of the chord that closes the disc at the bottom (the ring's end angle). */
    val chordY: Float
        get() = center.y + discRadius * sin(Math.toRadians(END_DEG.toDouble())).toFloat()

    /** The disc is the circle above the chord: same angles as the ring. */
    fun discAngles(): ArcSpan = ArcSpan(START_DEG, SWEEP_DEG)

    /** Left and right points where the disc circle meets [chordY]. */
    fun chordEnds(): Pair<Offset, Offset> =
        Pair(pointAt(discRadius, START_DEG), pointAt(discRadius, START_DEG + SWEEP_DEG))

    /** Position of the power dot on the ring, at the end of the power arc. */
    fun dotPosition(powerKw: Double?): Offset {
        val arc = powerArc(powerKw)
        return pointAt(ringRadius, arc.startAngle + arc.sweepAngle)
    }

    private fun pointAt(radius: Float, angleDeg: Float): Offset {
        val rad = Math.toRadians(angleDeg.toDouble())
        return Offset(
            center.x + radius * cos(rad).toFloat(),
            center.y + radius * sin(rad).toFloat(),
        )
    }

    companion object {
        const val SWEEP_DEG = 260f
        const val START_DEG = 140f
        const val MIN_KW = -60.0
        const val MAX_KW = 80.0

        /** Gap between the ring stroke and the disc, in the same unit as the radius. */
        const val DISC_GAP = 4f

        /** Angle at which the ring ends (open at the bottom): 40 degrees. */
        const val END_DEG = 40f

        private val ZERO_FRACTION: Float = (-MIN_KW / (MAX_KW - MIN_KW)).toFloat()

        /** Angle of zero power on the ring. */
        val zeroAngle: Float = START_DEG + SWEEP_DEG * ZERO_FRACTION

        /** The full track of the ring. */
        val trackSpan: ArcSpan = ArcSpan(START_DEG, SWEEP_DEG)

        /** Position of [powerKw] in the range [MIN_KW]..[MAX_KW], 0..1; null and NaN give zero. */
        fun fractionOf(powerKw: Double?): Float {
            if (powerKw == null || powerKw.isNaN()) return ZERO_FRACTION
            return ((powerKw.coerceIn(MIN_KW, MAX_KW) - MIN_KW) / (MAX_KW - MIN_KW)).toFloat()
        }

        /** The arc from zero power to [powerKw]: positive sweep for consumption, negative for regen. */
        fun powerArc(powerKw: Double?): ArcSpan {
            val sweep = SWEEP_DEG * (fractionOf(powerKw) - fractionOf(0.0))
            return ArcSpan(zeroAngle, sweep)
        }
    }
}
