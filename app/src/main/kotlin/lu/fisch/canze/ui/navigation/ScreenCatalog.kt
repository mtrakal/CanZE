package lu.fisch.canze.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import java.util.Locale
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.R
import lu.fisch.canze.classes.AppStrings

/**
 * A screen that can be the startup screen or sit on the custom tab. [key] is the text stored in the
 * settings and used by Android Auto: an explicit literal, never change it (not the class name, which
 * R8 or a refactoring may change).
 */
@Immutable
data class CatalogScreen(val key: String, val screen: Screen, @StringRes val title: Int, @DrawableRes val icon: Int) {
    /** The title as the menus show it: upper case, in the app language. */
    fun label(): String = AppStrings.getStringSingle(title).uppercase(Locale.getDefault())
}

/** The screens of the main menu tabs and of the custom tab, with the keys stored in the settings. */
object ScreenCatalog {
    const val CONSUMPTION: String = "consumption"
    const val CHARGING: String = "charging"
    const val BATTERY: String = "battery"
    const val DRIVING: String = "driving"
    const val CLIMATE: String = "climate"
    const val BRAKING: String = "braking"
    const val AVERAGE_SPEED: String = "average_speed"
    const val CHARGING_TECH: String = "charging_tech"
    const val DTC_READOUT: String = "dtc_readout"
    const val CHARGING_GRAPHS: String = "charging_graphs"
    const val FIRMWARE: String = "firmware"
    const val CHARGING_PREDICTION: String = "charging_prediction"
    const val ELM_TESTING: String = "elm_testing"
    const val CHARGING_HISTORY: String = "charging_history"
    const val AUX_BATT: String = "aux_battery"
    const val LEAK_CURRENTS: String = "leak_currents"
    const val TIRES: String = "tires"
    const val VOLTAGE_HEATMAP: String = "voltage_heatmap"
    const val TEMPERATURE_HEATMAP: String = "temperature_heatmap"
    const val RANGE: String = "range"
    const val ALL_DATA: String = "all_data"
    const val DASH: String = "dash"
    const val RESEARCH: String = "research"
    const val FIELD_TEST: String = "field_test"
    const val EXPERT_MODE: String = "expert_mode"
    const val SERVICE_REPORTS: String = "service_reports"
    const val DDT: String = "ddt"
    const val BUS_RECORDER: String = "bus_recorder"

    /** Every screen, in the order of the former ids. */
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

    /**
     * Screens of debug builds only, on the modern home screen (not startup screens, not on the custom tab):
     * the expert mode (reads and writes ECU configuration) and the service reports, not ready for everyone yet.
     */
    val debugOnly: List<CatalogScreen> = listOfNotNull(
        CatalogScreen(EXPERT_MODE, Screen.Expert, R.string.button_ExpertMode, R.drawable.button_test).takeIf { BuildConfig.DEBUG },
        CatalogScreen(SERVICE_REPORTS, Screen.ServiceReports, R.string.button_ServiceReports, R.drawable.button_test).takeIf { BuildConfig.DEBUG },
        CatalogScreen(DDT, Screen.Ddt, R.string.button_Ddt, R.drawable.button_test).takeIf { BuildConfig.DEBUG },
        CatalogScreen(BUS_RECORDER, Screen.BusRecorder, R.string.button_BusRecorder, R.drawable.button_microscope).takeIf { BuildConfig.DEBUG },
    )

    /** The keys of the main tab, in the startup menu order. */
    val mainMenu: List<String> = listOf(CONSUMPTION, CHARGING, BATTERY, DRIVING, CLIMATE, BRAKING, AVERAGE_SPEED)

    /** The keys of the technical tab, in the startup menu order. */
    val technicalMenu: List<String> = listOf(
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

    /** The keys of the experimental tab, in the startup menu order. */
    val experimentalMenu: List<String> = listOf(DASH, RESEARCH, FIELD_TEST)

    /** The screen with [key]; null for an unknown key (or null). */
    fun find(key: String?): CatalogScreen? = if (key == null) null else all.firstOrNull { it.key == key }
}
