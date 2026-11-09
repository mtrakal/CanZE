package lu.fisch.canze.ui.navigation

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

/**
 * The ids of [ScreenCatalog] are stored in the settings (startup screen, custom buttons) and used by
 * Android Auto, so each must keep opening the screen it opened as an Activity.
 */
class ScreenCatalogTest :
    ShouldSpec({
        should("open the same screens as the former activities for the stored ids") {
            ScreenCatalog.all.associate { it.id to it.screen } shouldBe mapOf(
                0 to Screen.Consumption,
                1 to Screen.Charging,
                2 to Screen.Battery,
                3 to Screen.Driving,
                4 to Screen.ClimaTech,
                5 to Screen.Braking,
                6 to Screen.Speedcontrol,
                7 to Screen.ChargingTech,
                8 to Screen.Dtc,
                9 to Screen.ChargingGraph,
                10 to Screen.Firmware,
                11 to Screen.Prediction,
                12 to Screen.ElmTest,
                13 to Screen.ChargingHist,
                14 to Screen.AuxBattTech,
                15 to Screen.LeakCurrents,
                16 to Screen.Tires,
                17 to Screen.HeatmapCellvoltage,
                18 to Screen.HeatmapBatcomp,
                19 to Screen.Range,
                20 to Screen.AllData,
                21 to Screen.Dash,
                22 to Screen.Research,
                23 to Screen.FieldTest,
            )
        }

        should("list every id of the three menus") {
            val menus = ScreenCatalog.mainMenu + ScreenCatalog.technicalMenu + ScreenCatalog.experimentalMenu
            menus.sorted() shouldBe ScreenCatalog.all.map { it.id }.sorted()
        }

        should("keep the order of the three menus") {
            ScreenCatalog.mainMenu shouldBe listOf(0, 1, 2, 3, 4, 5, 6)
            ScreenCatalog.technicalMenu shouldBe (7..20).toList()
            ScreenCatalog.experimentalMenu shouldBe listOf(21, 22, 23)
        }
    })
