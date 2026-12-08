package lu.fisch.canze.ui.navigation

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class ExitConfirmationTest :
    ShouldSpec({
        var time = 10_000L
        fun confirmation() = ExitConfirmation(windowMs = 2_000L, now = { time })

        should("only arm on the first press and leave on a second one within the window") {
            val exit = confirmation()
            exit.press() shouldBe false
            time += 1_999L
            exit.press() shouldBe true
        }

        should("arm again when the second press comes too late") {
            val exit = confirmation()
            exit.press() shouldBe false
            time += 2_001L
            exit.press() shouldBe false
            time += 500L
            exit.press() shouldBe true
        }

        should("start over after leaving") {
            val exit = confirmation()
            exit.press() shouldBe false
            exit.press() shouldBe true
            exit.press() shouldBe false
        }
    })
