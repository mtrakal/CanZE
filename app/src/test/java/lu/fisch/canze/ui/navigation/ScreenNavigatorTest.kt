package lu.fisch.canze.ui.navigation

import androidx.navigation3.runtime.NavKey
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

class ScreenNavigatorTest :
    ShouldSpec({
        class Setup {
            val events = mutableListOf<String>()
            val stack: MutableList<NavKey> = mutableListOf(Screen.Home)
            val navigator = ScreenNavigator({ events += "open ${Screens.id(it)}" }, { events += "close ${Screens.id(it)}" })
        }

        should("queue a screen opened before the back stack exists") {
            val s = Setup()

            s.navigator.open(Screen.Battery)
            s.navigator.entry.shouldBeNull()
            s.navigator.attach(s.stack)

            s.stack.shouldContainExactly(Screen.Home, Screen.Battery)
            s.navigator.entry shouldBe Screen.Battery
            s.events.shouldContainExactly("open Battery")
        }

        should("keep the entry screen while screens open above it") {
            val s = Setup()
            s.navigator.attach(s.stack)

            s.navigator.open(Screen.Settings)
            s.navigator.open(Screen.CanSee)

            s.navigator.entry shouldBe Screen.Settings
            s.events.shouldContainExactly("open Settings")
        }

        should("report a close once when the stack is back at the menu") {
            val s = Setup()
            s.navigator.attach(s.stack)
            s.navigator.open(Screen.Settings)

            s.stack.removeAt(s.stack.lastIndex)
            s.navigator.sync()
            s.navigator.sync()

            s.navigator.entry.shouldBeNull()
            s.events.shouldContainExactly("open Settings", "close Settings")
        }

        should("close every screen on popToHome") {
            val s = Setup()
            s.navigator.attach(s.stack)
            s.navigator.open(Screen.Settings)
            s.navigator.open(Screen.Logging)

            s.navigator.popToHome()

            s.stack.shouldContainExactly(Screen.Home)
            s.events.shouldContainExactly("open Settings", "close Settings")
        }
    })
