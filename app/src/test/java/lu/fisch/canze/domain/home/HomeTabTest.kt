package lu.fisch.canze.domain.home

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class HomeTabTest :
    ShouldSpec({
        should("pin the keys the settings store, in the order of the tabs") {
            HomeTab.entries.map { it.key } shouldBe listOf("main", "technical", "experimental", "custom")
        }

        should("have unique keys") {
            HomeTab.entries.map { it.key }.toSet().size shouldBe HomeTab.entries.size
        }

        should("find a tab by its key, and none for an unknown one") {
            HomeTab.entries.forEach { HomeTab.fromKey(it.key) shouldBe it }
            HomeTab.fromKey("bogus") shouldBe null
            HomeTab.fromKey("MAIN") shouldBe null
            HomeTab.fromKey("m1") shouldBe null
            HomeTab.fromKey(null) shouldBe null
        }
    })
