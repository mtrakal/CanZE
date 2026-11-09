package lu.fisch.canze.classes

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.ui.navigation.Screen

/**
 * The ids of `ActivityRegistry` are stored in the settings (startup screen, custom buttons) and
 * used by Android Auto, so each must keep opening the screen it opened as an Activity.
 */
class ActivityRegistryScreensTest :
    ShouldSpec({
        should("open the same screens as the former activities for the stored ids") {
            ActivityRegistry.SCREENS shouldBe mapOf(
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
            val menus = ActivityRegistry.ACTIVITIES_MAIN + ActivityRegistry.ACTIVITIES_TECHNICAL + ActivityRegistry.ACTIVITIES_EXPERIMENTAL
            menus.sorted() shouldBe ActivityRegistry.SCREENS.keys.sorted()
        }
    })
