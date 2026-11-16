package lu.fisch.canze.ui.navigation

import androidx.navigation3.runtime.NavKey
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class TopLevelTest :
    ShouldSpec({
        should("select the top-level screen alone or on top of home") {
            TopLevel.of(listOf(Screen.Home)) shouldBe TopLevel.HOME
            TopLevel.of(listOf(Screen.Home, Screen.Battery)) shouldBe TopLevel.BATTERY
            TopLevel.of(listOf(Screen.Range)) shouldBe TopLevel.RANGE
        }

        should("hide the bar on a nested screen and show it again after back") {
            val stack = mutableListOf<NavKey>(Screen.Home, Screen.Battery, Screen.Consumption)
            TopLevel.of(stack) shouldBe null
            TopLevel.of(listOf(Screen.Home, Screen.Consumption)) shouldBe null
            TopLevel.of(listOf(Screen.Home, Screen.Driving, Screen.Battery)) shouldBe null

            stack.removeAt(stack.lastIndex)
            TopLevel.of(stack) shouldBe TopLevel.BATTERY
        }

        should("replace the stack above home on a tap") {
            val stack = mutableListOf<NavKey>(Screen.Home, Screen.Battery, Screen.Consumption)

            stack.showTopLevel(TopLevel.CHARGING)
            stack shouldBe listOf(Screen.Home, Screen.Charging)

            stack.showTopLevel(TopLevel.HOME)
            stack shouldBe listOf(Screen.Home)
        }

        should("start from home when the stack has another root") {
            val stack = mutableListOf<NavKey>(Screen.Widget)

            stack.showTopLevel(TopLevel.DRIVING)

            stack shouldBe listOf(Screen.Home, Screen.Driving)
        }
    })
