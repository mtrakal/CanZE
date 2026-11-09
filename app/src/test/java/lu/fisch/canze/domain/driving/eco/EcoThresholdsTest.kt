package lu.fisch.canze.domain.driving.eco

import io.kotest.core.spec.style.ShouldSpec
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
