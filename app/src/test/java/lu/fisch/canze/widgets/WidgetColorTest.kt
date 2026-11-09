package lu.fisch.canze.widgets

import androidx.compose.ui.graphics.Color
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import lu.fisch.canze.classes.ColorRanges

class WidgetColorTest :
    ShouldSpec({
        should("decode rgb values as opaque, argb values with their alpha") {
            WidgetColor.decode("#ff0000") shouldBe Color(0xFFFF0000)
            WidgetColor.decode("0x3ee9ff") shouldBe Color(0xFF3EE9FF)
            WidgetColor.decode("#8000ff00") shouldBe Color(0x8000FF00)
            WidgetColor.decode("#ff30ff30") shouldBe Color(0xFF30FF30)
        }

        should("take a value below 0x1000000 as opaque even with an alpha written") {
            WidgetColor.decode("#00123456") shouldBe Color(0xFF123456)
        }

        should("show an undecodable colour as magenta") {
            WidgetColor.decode("red") shouldBe WidgetColor.INVALID
            WidgetColor.INVALID shouldBe Color(0xFFFF00FF)
        }

        val ranges = ColorRanges(
            (
                "[{'sid':'a','color':'#ff0000','from':-10,'to':0},{'sid':'b','color':'#00ff00','from':0,'to':5}," +
                    "{'sid':'a','color':'#0000ff','from':0,'to':10},{'sid':'a','color':'#ffff00','from':10,'to':30}]"
                ).replace("'", "\""),
        )

        should("pick the colour of the first range of the field holding the value") {
            ranges.getColor("a", -5.0, Color.Black) shouldBe Color.Red
            ranges.getColor("a", 0.0, Color.Black) shouldBe Color.Red
            ranges.getColor("a", 0.5, Color.Black) shouldBe Color.Blue
            ranges.getColor("b", 3.0, Color.Black) shouldBe Color.Green
        }

        should("fall back to the default colour outside the ranges") {
            ranges.getColor("a", 31.0, Color.Black) shouldBe Color.Black
            ranges.getColor("c", 0.0, Color.Gray) shouldBe Color.Gray
        }

        should("give the gradient stops of a field: its colours, min, range middles and max") {
            ranges.getColors("a") shouldContainExactly listOf(Color.Red, Color.Blue, Color.Yellow)
            ranges.getSpacings("a", -10, 30).toList() shouldContainExactly listOf(0f, 0.375f, 1f)
        }
    })
