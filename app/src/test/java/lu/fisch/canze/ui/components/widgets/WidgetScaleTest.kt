package lu.fisch.canze.ui.components.widgets

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class WidgetScaleTest :
    ShouldSpec({
        should("step by the minor ticks, the major ticks without them") {
            WidgetScale.tickUnit(minorTicks = 5, majorTicks = 10) shouldBe 5
            WidgetScale.tickUnit(minorTicks = 0, majorTicks = 10) shouldBe 10
        }

        should("make every major tick a labelled one, counting the labels") {
            val ticks = WidgetScale.ticks(minorTicks = 5, majorTicks = 10, start = 0.0, step = 10.0) { it <= 40 }

            ticks shouldContainExactly listOf(
                ScaleTick(0.0, 0),
                ScaleTick(10.0, null),
                ScaleTick(20.0, 1),
                ScaleTick(30.0, null),
                ScaleTick(40.0, 2),
            )
        }

        should("make every tick a major one without minor ticks") {
            WidgetScale.ticks(minorTicks = 0, majorTicks = 20, start = 3.0, step = -1.0) { it >= 1 }
                .map { it.majorIndex } shouldContainExactly listOf(0, 1, 2)
        }

        should("lay the vertical scale from the bottom (minimum) to the top") {
            // 0..100 in steps of 10 over 200 px: a tick every 20 px, labelled every 40 px
            val ticks = WidgetScale.vertical(minorTicks = 10, majorTicks = 20, min = 0, max = 100, length = 200.0)

            ticks.map { it.position } shouldContainExactly (0..10).map { 200.0 - it * 20 }
            ticks.mapNotNull { it.majorIndex } shouldContainExactly (0..5).toList()
            ticks.first().majorIndex shouldBe 0
        }

        should("stop after the first tick when the scale has no range (the old loop never ended)") {
            WidgetScale.vertical(minorTicks = 1, majorTicks = 5, min = 10, max = 10, length = 0.0) shouldContainExactly
                listOf(ScaleTick(0.0, 0))
        }
    })
