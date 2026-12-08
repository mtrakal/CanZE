package lu.fisch.canze.ui.components.widgets

import androidx.compose.ui.graphics.Color
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import lu.fisch.canze.classes.ColorRanges

class BarGeometryTest :
    ShouldSpec({
        val metrics = FakeTextMetrics(charWidth = 0.5, height = 0.7)

        should("leave room for the widest scale label, the ticks and the turned title") {
            // labels "-20" / "100" 18 px wide at 12 px, 20 px ticks, title 8 px high, 4 px gap
            BarGeometry.barWidth(width = 200, min = -20, max = 100, title = "Power", metrics = metrics) shouldBe 200 - 18 - 20 - 8 - 4
        }

        should("fill a bar from the bottom in proportion to the value") {
            BarGeometry.fill(value = 50, min = 0, max = 100, y = 10, height = 201, inverted = false) shouldBe BarGeometry.Fill(top = 111, height = 100)
        }

        should("clamp the value to the scale") {
            BarGeometry.fill(value = 150, min = 0, max = 100, y = 0, height = 201, inverted = false).height shouldBe 200
            BarGeometry.fill(value = -5, min = 0, max = 100, y = 0, height = 201, inverted = false).height shouldBe 0
        }

        should("negate an inverted value") {
            BarGeometry.fill(value = -50, min = 0, max = 100, y = 0, height = 201, inverted = true).height shouldBe 100
        }

        should("grow from the zero line with a negative minimum") {
            // zero line at 100 px of 201 for -100..100: a negative value grows down from it
            BarGeometry.fill(value = -50, min = -100, max = 100, y = 0, height = 201, inverted = false) shouldBe BarGeometry.Fill(top = 100, height = 50)
        }

        should("size the value to a seventh of the width, at most 40 px") {
            BarGeometry.valueSize(140) shouldBe 20f
            BarGeometry.valueSize(1000) shouldBe 40f
        }

        should("place a scale label left of the scale, sliding from above its tick to below it") {
            // at the bottom (position = length) the baseline is the tick, at the top the tick plus the text height
            WidgetScale.labelOrigin(textWidth = 10, textHeight = 8, right = 100, y = 0, position = 200.0, length = 200) shouldBe Point(74, 200)
            WidgetScale.labelOrigin(textWidth = 10, textHeight = 8, right = 100, y = 0, position = 0.0, length = 200) shouldBe Point(74, 8)
        }

        should("make a gradient of two or more colour ranges only") {
            val ranges = ColorRanges(
                "[{'sid':'p','color':'#ff0000','from':0,'to':10},{'sid':'p','color':'#00ff00','from':10,'to':20},{'sid':'q','color':'#00ff00','from':0,'to':20}]"
                    .replace("'", "\""),
            )
            ranges.getColors("q") shouldBe listOf(Color.Green)

            verticalGradient(ranges, "q", 0, 20, bottom = 99, top = 0).shouldBeNull()
            verticalGradient(ranges, "x", 0, 20, bottom = 99, top = 0).shouldBeNull()
        }
    })
