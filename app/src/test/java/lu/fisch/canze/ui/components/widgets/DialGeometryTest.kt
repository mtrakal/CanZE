package lu.fisch.canze.ui.components.widgets

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe

class DialGeometryTest :
    ShouldSpec({
        // the tacho dial: 240°, padding 5, in a 400 × 300 box
        val dial = DialGeometry(angle = 240.0, padding = 5, x = 0, y = 0, width = 400, height = 300)

        should("open 60° to each side of the bottom and cover 240°") {
            dial.alpha shouldBe 60.0
            dial.dist shouldBe 240.0
            dial.rightEnd shouldBe -30.0
            dial.leftEnd shouldBe 210.0
        }

        should("take the largest radius the box allows, minus the padding") {
            // the height limits: 300 / (1 + sin 30°) = 200, the width too: 400 / 2 = 200
            dial.radius shouldBe (195.0 plusOrMinus 1e-9)
            dial.center shouldBe Point(200, 200)
        }

        should("turn the needle from the minimum on the left to the maximum on the right") {
            dial.needleRotation(value = 0, min = 0, max = 100) shouldBe 150.0
            dial.needleRotation(value = 50, min = 0, max = 100) shouldBe 270.0
            dial.needleRotation(value = 100, min = 0, max = 100) shouldBe 390.0
        }

        should("start the needle at the hub and end it 45 px short of the arc") {
            val needle = dial.needle(180.0)

            needle shouldHaveSize 4
            needle[0] shouldBe dial.center
            // pointing left: the tip at radius - 45 = 150 left of the centre
            needle[2] shouldBe Point(50, 200)
        }

        should("draw the arc in 2° chunks closed from the left arm") {
            val arc = dial.arc()

            arc shouldHaveSize 121 + 1
            arc.first().x1 shouldBe 368 // centre + 195 × cos(-30°)
            arc.last() shouldBe Segment(31, 297, arc[arc.size - 2].x2, arc[arc.size - 2].y2)
        }

        should("draw the ticks inwards from the arc") {
            dial.tick(90.0, DialGeometry.MAJOR_TICK) shouldBe Segment(200, 5, 200, 17)
        }

        should("centre a label on its position and shift it inwards at the sides") {
            // at the top (90°): 24 px inside the arc, half the width left of it
            dial.labelOrigin(90.0, labelWidth = 20, labelHeight = 10) shouldBe Point(190, 34)
            // on the right (0°) the whole width goes left
            dial.labelOrigin(0.0, labelWidth = 20, labelHeight = 10) shouldBe Point(351, 205)
        }
    })
