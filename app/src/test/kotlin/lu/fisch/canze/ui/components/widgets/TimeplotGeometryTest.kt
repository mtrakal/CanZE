package lu.fisch.canze.ui.components.widgets

import androidx.compose.ui.graphics.Color
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import lu.fisch.canze.classes.TimePoint

class TimeplotGeometryTest :
    ShouldSpec({
        val metrics = FakeTextMetrics(charWidth = 0.5, height = 0.7)

        context("options") {
            should("draw dots without options or with 'dot'") {
                SeriesOptions(null).dot shouldBe true
                SeriesOptions("").dot shouldBe true
                SeriesOptions("alt,dot").dot shouldBe true
                SeriesOptions("gradient").dot shouldBe false
            }

            should("read the flags and the colour line") {
                val options = SeriesOptions("colorline[14.8],dot")
                options.colorLine shouldBe 14.8
                options.alt shouldBe false
                SeriesOptions("alt,gradient").alt shouldBe true
                SeriesOptions("alt,gradient").gradient shouldBe true
                SeriesOptions("full").full shouldBe true
                SeriesOptions("dot").colorLine.shouldBeNull()
            }
        }

        context("layout") {
            should("leave room for the scales and the time axis") {
                // "120" is 18 px wide, the time text 8 px high at 12 px
                TimeplotGeometry.layout(600, 300, 0, 120, 0, 0, "12:34:56", metrics) shouldBe TimeplotGeometry.Layout(600 - 18 - 20, 0, 300 - 8 - 15)
                // a second axis 0..100 takes the width of "100" and its ticks
                TimeplotGeometry.layout(600, 300, 0, 120, 0, 100, "12:34:56", metrics).altSpace shouldBe 18 + 20
            }

            should("measure the labels at the size they are drawn at, both axes inside the widget") {
                // 24 px labels: "120" is 36 px, "-100" on the second axis 48 px
                val layout = TimeplotGeometry.layout(300, 300, 0, 120, -100, 100, "12:34:56", metrics, majorTicks = 10, labelSize = 24f)
                layout.altSpace shouldBe 48 + 20
                layout.graphWidth shouldBe 300 - 36 - 20 - layout.altSpace
                // left labels end 16 px left of the scale and start inside; right ones start 16 px right of the axis
                val scaleX = 300 - layout.graphWidth - layout.altSpace
                (scaleX - 16 - 36 >= 0) shouldBe true
                (300 - layout.altSpace + 16 + 48 <= 300) shouldBe true
            }

            should("label the second axis in whole steps per major tick and stretch it to them") {
                // 0..100 over 0..120: 8.33 per 10 rounds to 8, 24 minor intervals of 4 → 0..96
                val scale = TimeplotGeometry.scale(minorTicks = 5, majorTicks = 10, min = 0, max = 120, minAlt = 0, maxAlt = 100, graphHeight = 240)

                scale.altStep shouldBe 8
                scale.realMaxAlt shouldBe 96.0
                scale.ticks.size shouldBe 25
            }

            should("keep the second axis without ticks") {
                TimeplotGeometry.scale(0, 0, 0, 120, 0, 100, 240) shouldBe TimeplotGeometry.Scale(emptyList(), 0, 100.0)
            }
        }

        context("time grid") {
            val a = listOf(TimePoint(10_000, 1.0), TimePoint(70_000, 2.0))
            val b = listOf(TimePoint(30_000, 1.0), TimePoint(90_000, 2.0))

            should("start backward at the newest and forward at the oldest second of all fields") {
                TimeplotGeometry.gridStart(listOf(a, b), backward = true, nowSeconds = 5) shouldBe TimeplotGeometry.GridStart(90, complete = true)
                TimeplotGeometry.gridStart(listOf(a, b), backward = false, nowSeconds = 5) shouldBe TimeplotGeometry.GridStart(10, complete = true)
            }

            should("stop at a field without points") {
                TimeplotGeometry.gridStart(listOf(a, emptyList(), b), backward = true, nowSeconds = 5) shouldBe TimeplotGeometry.GridStart(70, complete = false)
                TimeplotGeometry.gridStart(listOf(null, a), backward = true, nowSeconds = 5) shouldBe TimeplotGeometry.GridStart(5, complete = false)
                TimeplotGeometry.gridStart(emptyList(), backward = false, nowSeconds = 5) shouldBe TimeplotGeometry.GridStart(5, complete = false)
            }

            should("draw a line a minute back from the right edge, aligned to the start") {
                // start 90 s: 30 s after a full minute
                TimeplotGeometry.timeLines(start = 90, interval = 60, width = 200, graphWidth = 150, altSpace = 0, forward = false) shouldContainExactly
                    listOf(170L, 110L, 50L)
            }

            should("draw a line a minute on from the left edge forward") {
                TimeplotGeometry.timeLines(start = 90, interval = 60, width = 200, graphWidth = 150, altSpace = 20, forward = true) shouldContainExactly
                    listOf(30L, 90L, 150L)
            }

            should("draw no lines without an interval (a time scale above 60)") {
                TimeplotGeometry.timeLines(90, 0, 200, 150, 0, forward = false).shouldBeEmpty()
            }

            should("label the axis back from the newest point or now, forward from the oldest one") {
                TimeplotGeometry.axisStart(listOf(a, b), backward = true, nowMillis = 50_000) shouldBe 90_000
                TimeplotGeometry.axisStart(listOf(a, b), backward = false, nowMillis = 50_000) shouldBe 10_000
                TimeplotGeometry.axisStart(listOf(emptyList()), backward = true, nowMillis = 50_000) shouldBe 50_000
                TimeplotGeometry.axisTime(axisStart = 600_000, interval = 60, timeScale = 1, index = 2, backward = true) shouldBe 480_000
                TimeplotGeometry.axisTime(axisStart = 600_000, interval = 60, timeScale = 1, index = 2, backward = false) shouldBe 720_000
                TimeplotGeometry.isLabelledAxisLine(5, timeScale = 1) shouldBe true
                TimeplotGeometry.isLabelledAxisLine(5, timeScale = 2) shouldBe false
            }
        }

        context("points") {
            // a 100 × 100 graph at the origin for 0..100, one pixel per second
            val frame = PlotFrame(0, 0, 100, 100, 0, 100, 0, 100, 0, 100.0, 1)
            val gray = Color.Gray
            val points = listOf(TimePoint(10_000, 50.0), TimePoint(60_000, 20.0), TimePoint(100_000, 40.0))

            should("plot backward from the start on the right edge and drop points left of the graph") {
                val marks = TimeplotMarks.marks(points, SeriesOptions(""), frame, startSeconds = 100, backward = true) { gray }

                // newest first: 40 at x 100, 20 at x 60, 50 at x 10, joined by lines
                marks.filterIsInstance<PlotMark.Dot>().map { it.x } shouldContainExactly listOf(98, 58, 8)
                marks.filterIsInstance<PlotMark.Line>().map { it.segment } shouldContainExactly listOf(Segment(100, 60, 60, 80), Segment(60, 80, 10, 50))
            }

            should("drop the points older than the graph backward") {
                // starting at 150 s the point at 10 s lies 40 px left of the graph
                val marks = TimeplotMarks.marks(points, SeriesOptions("dot"), frame, startSeconds = 150, backward = true) { gray }

                marks.filterIsInstance<PlotMark.Dot>().map { it.x } shouldContainExactly listOf(48, 8)
            }

            should("plot forward from the start on the left edge and skip points beyond the graph") {
                val marks = TimeplotMarks.marks(points + TimePoint(500_000, 1.0), SeriesOptions("dot"), frame, startSeconds = 10, backward = false) { gray }

                marks.filterIsInstance<PlotMark.Dot>().map { it.x } shouldContainExactly listOf(-2, 48, 88)
            }

            should("fill down to the zero line, with the gradient when asked") {
                val full = TimeplotMarks.marks(points, SeriesOptions("full"), frame, startSeconds = 100, backward = true) { gray }
                val first = full.first()
                first.shouldBeInstanceOf<PlotMark.Area>()
                first.points shouldContainExactly listOf(Point(100, 60), Point(60, 80), Point(60, 100), Point(100, 100))
                first.gradient shouldBe false

                val gradient = TimeplotMarks.marks(points, SeriesOptions("gradient"), frame, startSeconds = 100, backward = true) { gray }
                (gradient.first() as PlotMark.Area).gradient shouldBe true
            }

            should("draw all points of a colour line at its height in the colours of their values") {
                val marks = TimeplotMarks.marks(points, SeriesOptions("colorline[90],dot"), frame, startSeconds = 100, backward = true) {
                    if (it > 30) Color.Red else Color.Green
                }

                marks.filterIsInstance<PlotMark.Dot>().map { it.y } shouldContainExactly listOf(8, 8, 8)
                marks.filterIsInstance<PlotMark.Dot>().map { it.color } shouldContainExactly listOf(Color.Red, Color.Green, Color.Red)
            }

            should("not connect a point near the origin") {
                TimeplotMarks.isErrorPoint(1.0, -2.0) shouldBe true
                TimeplotMarks.isErrorPoint(Double.NaN, 50.0) shouldBe true
                TimeplotMarks.isErrorPoint(3.0, 0.0) shouldBe false
            }
        }
    })
