package lu.fisch.canze.ui.components.widgets

import androidx.compose.ui.geometry.Offset
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class BarGraphGeometryTest :
    ShouldSpec({
        should("put a mark per value at its height, 2 px inside its slot") {
            // 4 slots of 50 px, 10 px per unit above min 0
            BarGraphGeometry.marks(listOf(0.0, 5.0, 10.0, 2.5), graphWidth = 200, height = 100, min = 0, max = 10) shouldContainExactly listOf(
                Offset(2f, 100f),
                Offset(52f, 50f),
                Offset(102f, 0f),
                Offset(152f, 75f),
            )
        }

        should("make the marks as wide as their slot less the padding") {
            BarGraphGeometry.markWidth(valueCount = 4, graphWidth = 200) shouldBe 46f
        }
    })
