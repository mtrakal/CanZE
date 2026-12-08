package lu.fisch.canze.ui.components.widgets

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class PlotterGeometryTest :
    ShouldSpec({
        val metrics = FakeTextMetrics(charWidth = 0.5, height = 0.7)

        should("leave room for the scale labels and their ticks") {
            // "100" is 18 px wide at 12 px
            PlotterGeometry.graphWidth(width = 300, min = 0, max = 100, metrics = metrics) shouldBe 300 - 18 - 20
        }

        should("keep every scale label inside the widget, also with 3 digits, minus signs and narrow widgets") {
            for ((min, max, major) in listOf(Triple(0, 120, 10), Triple(-100, 100, 50), Triple(80, 100, 10), Triple(-5, 5, 1))) {
                for (width in listOf(60, 120, 300)) {
                    val graph = PlotterGeometry.graphWidth(width, min, max, metrics, major)
                    val scaleX = width - graph
                    for (tick in 0..(max - min) / major) {
                        val text = (min + tick * major).toString()
                        val tw = metrics.width(text, SCALE_SIZE)
                        val origin = WidgetScale.labelOrigin(tw, metrics.height(text, SCALE_SIZE), scaleX, 0, 0.0, 100)
                        (origin.x >= 0) shouldBe true
                        (origin.x + tw <= width) shouldBe true
                    }
                }
            }
        }

        should("reserve space for the widest labelled value, at the size the labels are drawn at") {
            // "-100" (4 chars) is wider than "0" and "50" at 24 px: 0.5 * 24 * 4
            PlotterGeometry.labelWidth(min = -100, max = 0, majorTicks = 50, metrics = metrics, size = 24f) shouldBe 48
            // 2 digits at 12 px
            PlotterGeometry.labelWidth(min = 0, max = 95, majorTicks = 50, metrics = metrics) shouldBe 12
        }

        should("keep the space of the second axis unless both of its ends are -1") {
            PlotterGeometry.altSpace(minAlt = -1, maxAlt = -1, metrics = metrics) shouldBe 0
            // the default axis 0..0 still takes the space of "0"
            PlotterGeometry.altSpace(minAlt = 0, maxAlt = 0, metrics = metrics) shouldBe 6 + 20
        }

        should("put each value in the middle of its slot") {
            val plot = PlotterGeometry.plot(listOf(1.0, 1.0, 1.0, 1.0), graphWidth = 400, height = 100, min = 0, max = 10)

            plot.points.map { it.x } shouldContainExactly listOf(50, 150, 250, 350)
        }

        should("plot above the lowest value so far and report the lowest and highest one") {
            // h = 10 px per unit: 9 is the first (bottom line), 2 the new lowest, 5 lies 3 above it
            val plot = PlotterGeometry.plot(listOf(9.0, 2.0, 5.0, 1.0), graphWidth = 400, height = 100, min = 0, max = 10)

            plot.points.map { it.y } shouldContainExactly listOf(100, 100, 70, 100)
            plot.min shouldBe 1.0
            plot.max shouldBe 9.0
        }

        should("put an unknown value on the top line") {
            // NaN pixels end up as 0, as in the old drawing
            PlotterGeometry.plot(listOf(4.0, Double.NaN), graphWidth = 200, height = 100, min = 0, max = 10).points[1].y shouldBe 0
        }
    })
