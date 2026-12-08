package lu.fisch.canze.ui.components.widgets

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class KompassGeometryTest :
    ShouldSpec({
        val dial = DialGeometry(angle = 240.0, padding = 5, x = 0, y = 0, width = 400, height = 300)

        should("tick from 0 at the top to both ends") {
            // -30..30 in steps of 5: 240° / 12 = 20° per tick, a label every 10
            val (left, right) = KompassGeometry.ticks(dial, minorTicks = 5, majorTicks = 10, range = 60)

            left.map { it.position } shouldContainExactly (0..6).map { 90.0 + it * 20 }
            right.map { it.position } shouldContainExactly (0..6).map { 90.0 - it * 20 }
            left.mapNotNull { it.majorIndex } shouldContainExactly listOf(0, 1, 2, 3)
        }

        should("size the value to a seventh of the width, at most 40 px") {
            KompassGeometry.valueSize(210) shouldBe 30f
            KompassGeometry.valueSize(700) shouldBe 40f
        }
    })
