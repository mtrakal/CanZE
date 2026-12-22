package lu.fisch.canze.domain.home

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import lu.fisch.canze.ui.navigation.ScreenCatalog

class HomeGroupTest :
    ShouldSpec({
        should("put every catalog key in exactly one group") {
            val keys = HomeGroup.entries.flatMap { it.screenKeys }

            keys shouldContainExactlyInAnyOrder (ScreenCatalog.all + ScreenCatalog.debugOnly).map { it.key }
            // the expert mode, the service reports, DDT and the bus recorder only in debug builds (as the unit tests)
            keys.size shouldBe 28
        }

        should("keep the tile order and open single screens directly") {
            HomeGroup.entries.map { it.key } shouldBe listOf("driving", "battery", "charging", "range", "climate", "tires", "diagnostics", "expert")
            HomeGroup.entries.filter { it.opensDirectly } shouldBe listOf(HomeGroup.RANGE, HomeGroup.CLIMATE, HomeGroup.TIRES)
            HomeGroup.of(ScreenCatalog.LEAK_CURRENTS) shouldBe HomeGroup.BATTERY
            HomeGroup.of("unknown") shouldBe null
        }
    })
