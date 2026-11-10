package lu.fisch.canze.ui.navigation

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

/**
 * The keys of [ScreenCatalog] are stored in the settings (startup screen, custom tab) and used by
 * Android Auto, so each must keep its literal and the screen it opens.
 */
class ScreenCatalogTest :
    ShouldSpec({
        should("pin the stored keys and the screens they open") {
            ScreenCatalog.all.associate { it.key to it.screen } shouldBe mapOf(
                "consumption" to Screen.Consumption,
                "charging" to Screen.Charging,
                "battery" to Screen.Battery,
                "driving" to Screen.Driving,
                "climate" to Screen.ClimaTech,
                "braking" to Screen.Braking,
                "average_speed" to Screen.Speedcontrol,
                "charging_tech" to Screen.ChargingTech,
                "dtc_readout" to Screen.Dtc,
                "charging_graphs" to Screen.ChargingGraph,
                "firmware" to Screen.Firmware,
                "charging_prediction" to Screen.Prediction,
                "elm_testing" to Screen.ElmTest,
                "charging_history" to Screen.ChargingHist,
                "aux_battery" to Screen.AuxBattTech,
                "leak_currents" to Screen.LeakCurrents,
                "tires" to Screen.Tires,
                "voltage_heatmap" to Screen.HeatmapCellvoltage,
                "temperature_heatmap" to Screen.HeatmapBatcomp,
                "range" to Screen.Range,
                "all_data" to Screen.AllData,
                "dash" to Screen.Dash,
                "research" to Screen.Research,
                "field_test" to Screen.FieldTest,
            )
        }

        should("have unique keys") {
            ScreenCatalog.all.map { it.key }.toSet().size shouldBe ScreenCatalog.all.size
            ScreenCatalog.all.map { it.screen }.toSet().size shouldBe ScreenCatalog.all.size
        }

        should("find a screen by key, and no screen for an unknown key or none") {
            ScreenCatalog.find("tires")?.screen shouldBe Screen.Tires
            ScreenCatalog.find("nope") shouldBe null
            ScreenCatalog.find("") shouldBe null
            ScreenCatalog.find(null) shouldBe null
        }

        should("list every key of the three menus") {
            val menus = ScreenCatalog.mainMenu + ScreenCatalog.technicalMenu + ScreenCatalog.experimentalMenu
            menus.sorted() shouldBe ScreenCatalog.all.map { it.key }.sorted()
        }

        should("keep the order of the three menus") {
            ScreenCatalog.mainMenu shouldBe ScreenCatalog.all.take(7).map { it.key }
            ScreenCatalog.technicalMenu shouldBe ScreenCatalog.all.subList(7, 21).map { it.key }
            ScreenCatalog.experimentalMenu shouldBe ScreenCatalog.all.drop(21).map { it.key }
            ScreenCatalog.mainMenu.first() shouldBe "consumption"
            ScreenCatalog.technicalMenu.first() shouldBe "charging_tech"
            ScreenCatalog.experimentalMenu shouldBe listOf("dash", "research", "field_test")
        }

        should("list the driving HUD among the screens, serializable as a navigation key") {
            Screens.all.contains(Screen.DrivingHud) shouldBe true
            Screens.byId(Screens.id(Screen.DrivingHud)) shouldBe Screen.DrivingHud
            Screen.DrivingHud.serializer().descriptor.serialName shouldBe "lu.fisch.canze.ui.navigation.Screen.DrivingHud"
        }

        should("store the custom tab as comma separated keys and skip unknown ones") {
            val screens = CustomTabSelection.decode("tires, bogus,,battery")

            screens.map { it.key } shouldBe listOf("tires", "battery")
            CustomTabSelection.encode(screens) shouldBe "tires,battery"
            CustomTabSelection.decode(null) shouldBe emptyList()
            CustomTabSelection.decode("") shouldBe emptyList()
            CustomTabSelection.decode(ScreenCatalog.all.joinToString(",") { it.key }).size shouldBe CustomTabSelection.MAX_BUTTONS
        }
    })
