package lu.fisch.canze.ui.modern

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class ArcGaugeTest :
    ShouldSpec({
        should("sweep from 0 when the range holds it, clockwise up and counter-clockwise down") {
            valueSweep(70.0, -30.0, 70.0) shouldBe 182f
            valueSweep(-30.0, -30.0, 70.0) shouldBe -78f
            valueSweep(0.0, -30.0, 70.0) shouldBe 0f
        }

        should("start at the end of the range nearest to 0 and clamp values outside it") {
            valueSweep(140.0, 0.0, 140.0) shouldBe 260f
            valueSweep(200.0, 0.0, 140.0) shouldBe 260f
            valueSweep(-5.0, 0.0, 140.0) shouldBe 0f
        }

        should("draw no arc without a value") {
            valueSweep(null, 0.0, 140.0) shouldBe null
            valueSweep(Double.NaN, 0.0, 140.0) shouldBe null
        }
    })
