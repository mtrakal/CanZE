package lu.fisch.canze.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.classes.AppStrings

/**
 * A screen that can be the startup screen or sit on the custom tab. [id] is the number stored in the
 * settings and used by Android Auto: never change it.
 */
data class CatalogScreen(val id: Int, val screen: Screen, @StringRes val title: Int, @DrawableRes val icon: Int) {
    /** The title as the menus show it: upper case, in the app language. */
    fun label(): String = AppStrings.getStringSingle(title).uppercase(Locale.getDefault())
}

/** The screens of the main menu tabs and of the custom tab, with the ids stored in the settings. */
object ScreenCatalog {
    const val CONSUMPTION: Int = 0
    const val CHARGING: Int = 1
    const val BATTERY: Int = 2
    const val DRIVING: Int = 3
    const val CLIMATE: Int = 4
    const val BRAKING: Int = 5
    const val AVERAGE_SPEED: Int = 6
    const val CHARGING_TECH: Int = 7
    const val DTC_READOUT: Int = 8
    const val CHARGING_GRAPHS: Int = 9
    const val FIRMWARE: Int = 10
    const val CHARGING_PREDICTION: Int = 11
    const val ELM_TESTING: Int = 12
    const val CHARGING_HISTORY: Int = 13
    const val AUX_BATT: Int = 14
    const val LEAK_CURRENTS: Int = 15
    const val TIRES: Int = 16
    const val VOLTAGE_HEATMAP: Int = 17
    const val TEMPERATURE_HEATMAP: Int = 18
    const val RANGE: Int = 19
    const val ALL_DATA: Int = 20
    const val DASH: Int = 21
    const val RESEARCH: Int = 22
    const val FIELD_TEST: Int = 23

    /** Places on the custom tab. */
    const val CUSTOM_BUTTONS: Int = 14

    /** Every screen, ordered by id. */
    val all: List<CatalogScreen> = listOf(
        CatalogScreen(CONSUMPTION, Screen.Consumption, R.string.button_Consumption, R.drawable.button_consumption),
        CatalogScreen(CHARGING, Screen.Charging, R.string.button_Charging, R.drawable.button_charge),
        CatalogScreen(BATTERY, Screen.Battery, R.string.button_Battery, R.drawable.button_battery),
        CatalogScreen(DRIVING, Screen.Driving, R.string.button_Driving, R.drawable.button_drive),
        CatalogScreen(CLIMATE, Screen.ClimaTech, R.string.button_Climate, R.drawable.button_climate),
        CatalogScreen(BRAKING, Screen.Braking, R.string.button_Braking, R.drawable.button_brake),
        CatalogScreen(AVERAGE_SPEED, Screen.Speedcontrol, R.string.button_speedcontrol, R.drawable.button_speedcam),
        CatalogScreen(CHARGING_TECH, Screen.ChargingTech, R.string.button_ChargingTech, R.drawable.button_charge),
        CatalogScreen(DTC_READOUT, Screen.Dtc, R.string.button_DtcReadout, R.drawable.button_attention),
        CatalogScreen(CHARGING_GRAPHS, Screen.ChargingGraph, R.string.button_ChargingGraphs, R.drawable.button_charging_graphs),
        CatalogScreen(FIRMWARE, Screen.Firmware, R.string.button_Firmware, R.drawable.button_firmware),
        CatalogScreen(CHARGING_PREDICTION, Screen.Prediction, R.string.button_ChargingPrediction, R.drawable.button_prediction),
        CatalogScreen(ELM_TESTING, Screen.ElmTest, R.string.button_ElmTesting, R.drawable.button_elm327),
        CatalogScreen(CHARGING_HISTORY, Screen.ChargingHist, R.string.button_chargingHistory, R.drawable.button_charginghist),
        CatalogScreen(AUX_BATT, Screen.AuxBattTech, R.string.button_AuxBatt, R.drawable.button_auxbat),
        CatalogScreen(LEAK_CURRENTS, Screen.LeakCurrents, R.string.button_LeakCurrents, R.drawable.button_leak),
        CatalogScreen(TIRES, Screen.Tires, R.string.button_Tires, R.drawable.button_tire),
        CatalogScreen(VOLTAGE_HEATMAP, Screen.HeatmapCellvoltage, R.string.button_HeatmapVoltage, R.drawable.button_lightning),
        CatalogScreen(TEMPERATURE_HEATMAP, Screen.HeatmapBatcomp, R.string.button_HeatmapTemperature, R.drawable.button_batterytemp),
        CatalogScreen(RANGE, Screen.Range, R.string.button_Range, R.drawable.button_range),
        CatalogScreen(ALL_DATA, Screen.AllData, R.string.button_AllData, R.drawable.button_alldata),
        CatalogScreen(DASH, Screen.Dash, R.string.button_Dash, R.drawable.button_dash),
        CatalogScreen(RESEARCH, Screen.Research, R.string.button_Research, R.drawable.button_microscope),
        CatalogScreen(FIELD_TEST, Screen.FieldTest, R.string.button_FieldTest, R.drawable.button_test),
    )

    /** The ids of the main tab, in the startup menu order. */
    val mainMenu: List<Int> = listOf(CONSUMPTION, CHARGING, BATTERY, DRIVING, CLIMATE, BRAKING, AVERAGE_SPEED)

    /** The ids of the technical tab, in the startup menu order. */
    val technicalMenu: List<Int> = listOf(
        CHARGING_TECH,
        DTC_READOUT,
        CHARGING_GRAPHS,
        FIRMWARE,
        CHARGING_PREDICTION,
        ELM_TESTING,
        CHARGING_HISTORY,
        AUX_BATT,
        LEAK_CURRENTS,
        TIRES,
        VOLTAGE_HEATMAP,
        TEMPERATURE_HEATMAP,
        RANGE,
        ALL_DATA,
    )

    /** The ids of the experimental tab, in the startup menu order. */
    val experimentalMenu: List<Int> = listOf(DASH, RESEARCH, FIELD_TEST)

    /** The screen with [id]; null for an unknown id such as -1 (none). */
    fun find(id: Int): CatalogScreen? = all.firstOrNull { it.id == id }
}
