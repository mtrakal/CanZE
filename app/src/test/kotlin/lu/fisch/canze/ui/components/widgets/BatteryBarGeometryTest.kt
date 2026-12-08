package lu.fisch.canze.ui.components.widgets

import androidx.compose.ui.graphics.Color
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.ui.theme.WidgetPalette

class BatteryBarGeometryTest :
    ShouldSpec({
        should("colour the battery by its temperature") {
            BatteryBarGeometry.color(-21, WidgetPalette) shouldBe Color.Black
            BatteryBarGeometry.color(-20, WidgetPalette) shouldBe WidgetPalette.blue
            BatteryBarGeometry.color(0, WidgetPalette) shouldBe WidgetPalette.gray
            BatteryBarGeometry.color(15, WidgetPalette) shouldBe WidgetPalette.green
            BatteryBarGeometry.color(22, WidgetPalette) shouldBe WidgetPalette.yellow
            BatteryBarGeometry.color(25, WidgetPalette) shouldBe WidgetPalette.red
        }

        should("fill in proportion to the value without clamping") {
            BatteryBarGeometry.fillHeight(value = 10, min = -30, max = 40, height = 71) shouldBe 40
            BatteryBarGeometry.fillHeight(value = 50, min = -30, max = 40, height = 71) shouldBe 80
        }
    })
