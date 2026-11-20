package lu.fisch.canze.ui.navigation

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class HomeListTest :
    ShouldSpec({
        val menu = listOf(Screen.Home)
        val home = TopLevel.HOME.ordinal

        should("list the Home page of the modern menu on a two-pane window, also under an opened screen") {
            showsHomeList(modern = true, twoPanes = true, backStack = menu, page = home) shouldBe true
            showsHomeList(modern = true, twoPanes = true, backStack = menu + Screen.Consumption, page = home) shouldBe true
        }

        should("keep the whole window for the other pages") {
            showsHomeList(modern = true, twoPanes = true, backStack = menu, page = TopLevel.BATTERY.ordinal) shouldBe false
        }

        should("keep one pane on a narrow window, in the classic style and without the menu at the root") {
            showsHomeList(modern = true, twoPanes = false, backStack = menu, page = home) shouldBe false
            showsHomeList(modern = false, twoPanes = true, backStack = menu, page = home) shouldBe false
            showsHomeList(modern = true, twoPanes = true, backStack = listOf(Screen.Widget), page = home) shouldBe false
            showsHomeList(modern = true, twoPanes = true, backStack = emptyList(), page = home) shouldBe false
        }
    })
