package lu.fisch.canze.ui.navigation

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class BackPolicyTest :
    ShouldSpec({
        val overDriving = listOf(Screen.Home, Screen.Driving, Screen.DrivingHud)

        should("pop the HUD and the driving screen in landscape") {
            entriesToPop(overDriving, landscape = true) shouldBe 2
        }

        should("pop only the HUD in portrait") {
            entriesToPop(overDriving, landscape = false) shouldBe 1
        }

        should("pop one entry for any other screen") {
            entriesToPop(listOf(Screen.Home, Screen.Battery), landscape = true) shouldBe 1
            entriesToPop(listOf(Screen.Home, Screen.Settings, Screen.DrivingHud), landscape = true) shouldBe 1
            entriesToPop(listOf(Screen.Home, Screen.Driving), landscape = true) shouldBe 1
        }

        should("never pop the first entry with the HUD") {
            entriesToPop(listOf(Screen.Driving, Screen.DrivingHud), landscape = true) shouldBe 1
        }
    })
