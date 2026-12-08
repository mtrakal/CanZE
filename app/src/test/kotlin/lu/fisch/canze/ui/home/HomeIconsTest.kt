package lu.fisch.canze.ui.home

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.R
import lu.fisch.canze.domain.home.HomeTab

class HomeIconsTest :
    ShouldSpec({
        should("show the icon of the tab") {
            HomeIcons.forTab(HomeTab.MAIN, 5) shouldBe R.mipmap.ic_launcher
            HomeIcons.forTab(HomeTab.TECHNICAL, 5) shouldBe R.drawable.fragment_technical
            HomeIcons.forTab(HomeTab.EXPERIMENTAL, 5) shouldBe R.drawable.fragment_experimental
        }

        should("keep the icon of the previous tab on the custom tab") {
            HomeIcons.forTab(HomeTab.CUSTOM, R.drawable.fragment_experimental) shouldBe R.drawable.fragment_experimental
        }
    })
