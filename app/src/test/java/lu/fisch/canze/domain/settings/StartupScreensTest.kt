package lu.fisch.canze.domain.settings

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.home.HomeTab

class StartupScreensTest :
    ShouldSpec({
        should("pin the choice values of the tabs") {
            HomeTab.entries.map { StartupScreens.valueOf(it) } shouldBe listOf("tab:main", "tab:technical", "tab:experimental", "tab:custom")
        }

        should("tell a tab value from a screen key") {
            HomeTab.entries.forEach { StartupScreens.tabOf(StartupScreens.valueOf(it)) shouldBe it }
            StartupScreens.tabOf("charging_tech") shouldBe null
            StartupScreens.tabOf("tab:bogus") shouldBe null
            StartupScreens.tabOf("m1") shouldBe null
        }
    })
