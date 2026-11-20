package lu.fisch.canze.ui.navigation

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class TopLevelTest :
    ShouldSpec({
        should("find the top-level destination of a screen") {
            TopLevel.of(Screen.Home) shouldBe TopLevel.HOME
            TopLevel.of(Screen.Range) shouldBe TopLevel.RANGE
            TopLevel.of(Screen.Consumption) shouldBe null
            TopLevel.of(null) shouldBe null
        }

        should("select the page while only the menu is open") {
            TopLevel.selected(listOf(Screen.Home), 0) shouldBe TopLevel.HOME
            TopLevel.selected(listOf(Screen.Home), 2) shouldBe TopLevel.BATTERY
        }

        should("hide the bar while a screen is open above the menu") {
            TopLevel.selected(listOf(Screen.Home, Screen.Consumption), 2) shouldBe null
            TopLevel.selected(listOf(Screen.Widget), 0) shouldBe null
        }

        should("keep the page selected while a screen is shown beside the menu") {
            TopLevel.selected(listOf(Screen.Home, Screen.Consumption), 0, besideList = true) shouldBe TopLevel.HOME
            TopLevel.selected(listOf(Screen.Widget, Screen.Consumption), 0, besideList = true) shouldBe null
        }
    })
