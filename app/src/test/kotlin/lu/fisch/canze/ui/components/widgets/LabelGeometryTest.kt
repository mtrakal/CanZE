package lu.fisch.canze.ui.components.widgets

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class LabelGeometryTest :
    ShouldSpec({
        val metrics = FakeTextMetrics(charWidth = 0.5, height = 0.7)

        should("grow the value until it no longer fits into 90 % of the height") {
            // height round(0.7 × size) reaches 90 at size 128, the width 2 × size stays below 450
            LabelGeometry.valueSize("96", width = 500, height = 100, metrics = metrics) shouldBe 128
        }

        should("grow the value until it no longer fits into 90 % of the width") {
            // width 5 × 0.5 × size >= 90 at size 36
            LabelGeometry.valueSize("12345", width = 100, height = 500, metrics = metrics) shouldBe 36
        }

        should("start at 10 px even when that does not fit") {
            LabelGeometry.valueSize("12345", width = 10, height = 10, metrics = metrics) shouldBe 10
        }

        should("centre the value on its bounds") {
            // 2 chars at 20 px: 20 wide, 14 high
            LabelGeometry.valueOrigin("96", x = 10, y = 20, width = 100, height = 50, size = 20, metrics = metrics) shouldBe Point(50, 52)
        }

        should("put the title 8 px inside the top left corner, below its height") {
            LabelGeometry.titleOrigin("SOH", x = 0, y = 0, metrics = metrics) shouldBe Point(8, 22)
        }
    })
