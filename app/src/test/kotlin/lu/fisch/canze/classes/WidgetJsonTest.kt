package lu.fisch.canze.classes

import androidx.compose.ui.graphics.Color
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

/** The widget specs (color ranges, intervals, options) as the screens write them: JSON with ' quotes. */
class WidgetJsonTest :
    ShouldSpec({
        fun json(spec: String) = spec.replace("'", "\"")

        should("read color ranges with their sid, colour and bounds") {
            val ranges = ColorRanges(
                json("[{'sid':'p','color':'#ff0000','from':-40,'to':0},{'sid':'p','color':'#00ff00','from':0,'to':100},{'color':'#0000ff','from':0,'to':5}]"),
            )
            ranges.getColor("p", -10.0, Color.Black) shouldBe Color.Red
            ranges.getColor("p", 50.0, Color.Black) shouldBe Color.Green
            ranges.getColor("p", 500.0, Color.Black) shouldBe Color.Black
            ranges.getColor(null, 1.0, Color.Black) shouldBe Color.Blue
            ranges.getColors("p") shouldBe listOf(Color.Red, Color.Green)
        }

        should("read an empty list of color ranges") {
            ColorRanges("[]").getColors("p") shouldBe emptyList()
        }

        should("read intervals per sid, -1 for an unknown sid") {
            val intervals = Intervals(json("{'654.42':10000,'427.49':2000}"))
            intervals.getInterval("654.42") shouldBe 10000
            intervals.getInterval("427.49") shouldBe 2000
            intervals.getInterval("x") shouldBe -1
            Intervals("{}").getInterval("x") shouldBe -1
        }

        should("read options per sid, null for an unknown sid") {
            val options = Options(json("{'a':'colorline[14.8],dot','b':'alt'}"))
            options.getOption("a") shouldBe "colorline[14.8],dot"
            options.getOption("b") shouldBe "alt"
            options.getOption("x") shouldBe null
        }
    })
