package lu.fisch.canze.ui.home

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.home.HomeGroup
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.navigation.ScreenCatalog

class HomeGroupsTest :
    ShouldSpec({
        should("list the driving HUD right after the driving screen") {
            val driving = homeGroups(ScreenCatalog.all).first { it.first == HomeGroup.DRIVING }.second
            driving.map { it.screen } shouldBe listOf(Screen.Driving, Screen.DrivingHud, Screen.Consumption, Screen.Braking, Screen.Speedcontrol)
        }

        should("list the HUD only in the driving group") {
            homeGroups(ScreenCatalog.all).count { (_, screens) -> DRIVING_HUD in screens } shouldBe 1
        }

        should("leave the HUD out when the driving screen is not available") {
            val groups = homeGroups(ScreenCatalog.all.filter { it.key != ScreenCatalog.DRIVING })
            groups.flatMap { it.second }.contains(DRIVING_HUD) shouldBe false
        }

        should("keep the HUD out of the screen catalog (no startup screen, no custom button)") {
            ScreenCatalog.all.any { it.screen == Screen.DrivingHud } shouldBe false
        }
    })
