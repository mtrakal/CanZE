package lu.fisch.canze.ui.modern

import androidx.compose.ui.geometry.Offset
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import kotlin.math.sin

class GaugeGeometryTest :
    ShouldSpec({
        val tolerance = 0.01

        should("place the zero point at 60/140 of the sweep from the start") {
            GaugeGeometry.zeroAngle.toDouble() shouldBe (251.43 plusOrMinus tolerance)
        }

        should("have no sweep for zero, null and NaN power") {
            GaugeGeometry.powerArc(0.0).sweepAngle shouldBe 0f
            GaugeGeometry.powerArc(null).sweepAngle shouldBe 0f
            GaugeGeometry.powerArc(Double.NaN).sweepAngle shouldBe 0f
        }

        should("sweep clockwise from zero to the maximum, ending at 40 degrees") {
            val arc = GaugeGeometry.powerArc(80.0)

            arc.startAngle.toDouble() shouldBe (251.43 plusOrMinus tolerance)
            arc.sweepAngle.toDouble() shouldBe (148.57 plusOrMinus tolerance)
            ((arc.startAngle + arc.sweepAngle) % 360f).toDouble() shouldBe (40.0 plusOrMinus tolerance)
        }

        should("sweep counter-clockwise for regeneration down to the minimum") {
            GaugeGeometry.powerArc(-60.0).sweepAngle.toDouble() shouldBe (-111.43 plusOrMinus tolerance)
        }

        should("scale the sweep linearly between zero and the maximum") {
            GaugeGeometry.powerArc(40.0).sweepAngle.toDouble() shouldBe (74.29 plusOrMinus tolerance)
        }

        should("clamp power outside the range and treat infinities as the limits") {
            GaugeGeometry.powerArc(500.0) shouldBe GaugeGeometry.powerArc(80.0)
            GaugeGeometry.powerArc(-100.0) shouldBe GaugeGeometry.powerArc(-60.0)
            GaugeGeometry.powerArc(Double.POSITIVE_INFINITY) shouldBe GaugeGeometry.powerArc(80.0)
            GaugeGeometry.powerArc(Double.NEGATIVE_INFINITY) shouldBe GaugeGeometry.powerArc(-60.0)
        }

        should("map the power range to a fraction from 0 to 1") {
            GaugeGeometry.fractionOf(-60.0) shouldBe 0f
            GaugeGeometry.fractionOf(80.0) shouldBe 1f
            GaugeGeometry.fractionOf(null) shouldBe GaugeGeometry.fractionOf(0.0)
            GaugeGeometry.fractionOf(Double.NaN) shouldBe GaugeGeometry.fractionOf(0.0)
        }

        should("grow the sweep monotonically with power") {
            val sweeps = (-60..80 step 5).map { GaugeGeometry.powerArc(it.toDouble()).sweepAngle }

            sweeps.zipWithNext().forEach { (a, b) -> (a < b) shouldBe true }
        }

        should("draw the track as the open 260 degree ring starting at 140 degrees") {
            GaugeGeometry.trackSpan shouldBe ArcSpan(140f, 260f)
        }

        should("put the power dot on the ring at the end of the arc") {
            val geometry = GaugeGeometry(ringRadius = 135f, strokeWidth = 20f, center = Offset(416f, 165f))

            for (kw in -60..80 step 5) {
                val dot = geometry.dotPosition(kw.toDouble())
                (dot - geometry.center).getDistance().toDouble() shouldBe (135.0 plusOrMinus tolerance)
            }

            val zero = geometry.dotPosition(0.0)
            val angle = Math.toRadians(GaugeGeometry.zeroAngle.toDouble())
            zero.x.toDouble() shouldBe (416.0 + 135.0 * Math.cos(angle) plusOrMinus tolerance)
            zero.y.toDouble() shouldBe (165.0 + 135.0 * sin(angle) plusOrMinus tolerance)
        }

        should("derive the HUD disc from its ring") {
            val geometry = GaugeGeometry(ringRadius = 135f, strokeWidth = 20f, center = Offset(416f, 165f))

            geometry.discRadius shouldBe 121f
            geometry.chordY.toDouble() shouldBe (243.0 plusOrMinus 0.5)
        }

        should("derive the portrait disc from its ring") {
            val geometry = GaugeGeometry(ringRadius = 86f, strokeWidth = 16f, center = Offset(173f, 100f))

            geometry.discRadius shouldBe 74f
            geometry.chordY.toDouble() shouldBe (147.6 plusOrMinus 0.5)
        }

        should("use the disc arc above the chord, same angles as the ring") {
            val geometry = GaugeGeometry(ringRadius = 135f, strokeWidth = 20f, center = Offset(416f, 165f))

            geometry.discAngles() shouldBe ArcSpan(140f, 260f)
        }

        should("put both chord ends on the disc circle at y = chordY") {
            val geometry = GaugeGeometry(ringRadius = 135f, strokeWidth = 20f, center = Offset(416f, 165f))
            val (left, right) = geometry.chordEnds()

            listOf(left, right).forEach { end ->
                (end - geometry.center).getDistance().toDouble() shouldBe
                    (geometry.discRadius.toDouble() plusOrMinus tolerance)
                end.y.toDouble() shouldBe (geometry.chordY.toDouble() plusOrMinus tolerance)
            }
            (left.x < right.x) shouldBe true
        }
    })
