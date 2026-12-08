package lu.fisch.canze.domain.driving.eco

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe

class EcoThresholdsTest :
    ShouldSpec({
        should("have the default limits 15 and 40 kW and the documented ranges") {
            EcoThresholds.DEFAULT shouldBe EcoThresholds(15, 40)
            EcoThresholds.ECO_RANGE shouldBe 5..30
            EcoThresholds.HIGH_RANGE shouldBe 20..80
            EcoThresholds.HYSTERESIS_KW shouldBe 2.0
            EcoThresholds.REGEN_ENTER_KW shouldBe -1.0
            EcoThresholds.REGEN_LEAVE_KW shouldBe 1.0
        }

        context("the dynamics scale with the default limits 15 / 40 kW") {
            val limits = EcoThresholds.DEFAULT

            should("be blue (0) from 10 kW of regeneration on, the colour kept for charging") {
                limits.dynamicsOf(-60.0) shouldBe 0f
                limits.dynamicsOf(-10.0) shouldBe 0f
                limits.dynamicsOf(Double.NEGATIVE_INFINITY) shouldBe 0f
            }

            should("be green (1) for NaN, the idle band and up to the eco limit") {
                limits.dynamicsOf(Double.NaN) shouldBe 1f
                limits.dynamicsOf(-1.0) shouldBe 1f
                limits.dynamicsOf(0.0) shouldBe 1f
                limits.dynamicsOf(15.0) shouldBe 1f
            }

            should("hit yellow halfway, red at the high limit and purple at 1.5 times the high limit") {
                limits.dynamicsOf(27.5) shouldBe 2f
                limits.dynamicsOf(40.0) shouldBe 3f
                limits.dynamicsOf(60.0) shouldBe 4f
                limits.dynamicsOf(250.0) shouldBe 4f
                limits.dynamicsOf(Double.POSITIVE_INFINITY) shouldBe 4f
            }

            should("blend linearly between the stops") {
                limits.dynamicsOf(-5.5) shouldBe (0.5f plusOrMinus 1e-6f)
                limits.dynamicsOf(21.25) shouldBe (1.5f plusOrMinus 1e-6f)
                limits.dynamicsOf(50.0) shouldBe (3.5f plusOrMinus 1e-6f)
            }

            should("never go down when the power goes up") {
                val values = (-20..120).map { limits.dynamicsOf(it.toDouble()) }
                values.zipWithNext().all { (a, b) -> b >= a } shouldBe true
            }
        }

        should("use the coerced limits for the dynamics") {
            EcoThresholds(30, 20).dynamicsOf(35.0) shouldBe 3f
        }

        should("keep valid pairs unchanged") {
            EcoThresholds(15, 40).coerced() shouldBe EcoThresholds(15, 40)
            EcoThresholds(30, 80).coerced() shouldBe EcoThresholds(30, 80)
        }

        should("coerce out of range limits into their ranges") {
            EcoThresholds(2, 100).coerced() shouldBe EcoThresholds(5, 80)
        }

        should("move the high limit above the eco limit when they are inverted or equal") {
            EcoThresholds(30, 20).coerced() shouldBe EcoThresholds(30, 35)
            EcoThresholds(25, 25).coerced() shouldBe EcoThresholds(25, 30)
        }

        should("always give an eco limit in its range, a high limit in its range and eco below high") {
            for (eco in -10..100) {
                for (high in -10..120) {
                    val coerced = EcoThresholds(eco, high).coerced()

                    (coerced.ecoLimitKw in EcoThresholds.ECO_RANGE) shouldBe true
                    (coerced.highLimitKw in EcoThresholds.HIGH_RANGE) shouldBe true
                    (coerced.ecoLimitKw < coerced.highLimitKw) shouldBe true
                }
            }
        }
    })
