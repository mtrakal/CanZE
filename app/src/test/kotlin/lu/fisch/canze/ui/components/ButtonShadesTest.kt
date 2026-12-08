package lu.fisch.canze.ui.components

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class ButtonShadesTest :
    ShouldSpec({
        val light = 0xFFD6D7D7.toInt()
        val dark = 0xFF5A595B.toInt()

        should("take the theme from the red part") {
            ButtonShades.isDark(light) shouldBe false
            ButtonShades.isDark(dark) shouldBe true
            ButtonShades.isDark(0xFFA00000.toInt()) shouldBe true
            ButtonShades.isDark(0xFFA10000.toInt()) shouldBe false
        }

        should("take green and blue when warmer, red and green when colder in the light theme") {
            ButtonShades.heat(light, 0) shouldBe light
            ButtonShades.heat(light, 5) shouldBe 0xFFD6D2D2.toInt()
            ButtonShades.heat(light, -5) shouldBe 0xFFD1D2D7.toInt()
        }

        should("add red when warmer, blue when colder in the dark theme") {
            ButtonShades.heat(dark, 0) shouldBe dark
            ButtonShades.heat(dark, 5) shouldBe 0xFF5F595B.toInt()
            ButtonShades.heat(dark, -5) shouldBe 0xFF5A5960.toInt()
        }

        should("clamp the delta to 62") {
            ButtonShades.heat(light, 500) shouldBe ButtonShades.heat(light, 62)
            ButtonShades.heat(dark, -500) shouldBe ButtonShades.heat(dark, -62)
            ButtonShades.heat(light, 62) shouldBe 0xFFD69999.toInt()
            ButtonShades.heat(dark, -62) shouldBe 0xFF5A5999.toInt()
        }

        should("make the alarm colour") {
            ButtonShades.alarm(light) shouldBe 0xFFD6B7B7.toInt()
            ButtonShades.alarm(dark) shouldBe 0xFF7A595B.toInt()
        }
    })
