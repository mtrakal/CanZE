package lu.fisch.canze.ui.home

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.R

class HomeIconsTest :
    ShouldSpec({
        should("show the icon of the tab") {
            HomeIcons.forPage(0, 5) shouldBe R.mipmap.ic_launcher
            HomeIcons.forPage(1, 5) shouldBe R.drawable.fragment_technical
            HomeIcons.forPage(2, 5) shouldBe R.drawable.fragment_experimental
        }

        should("keep the icon of the previous tab on the custom tab") {
            HomeIcons.forPage(3, R.drawable.fragment_experimental) shouldBe R.drawable.fragment_experimental
        }
    })
