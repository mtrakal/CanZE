package lu.fisch.canze.ui.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.ui.navigation.CatalogScreen
import lu.fisch.canze.ui.navigation.CustomTabSelection
import lu.fisch.canze.ui.navigation.Screen

/** A label from a string resource or a fixed text. */
@Immutable
sealed interface Label {
    data class Res(@StringRes val id: Int) : Label

    data class Text(val text: String) : Label
}

/**
 * One button of the main menu. [screen] is the Compose screen it opens; an invisible button keeps its place in the grid, as `View.INVISIBLE` did.
 */
@Immutable
data class HomeButton(val label: Label, @DrawableRes val icon: Int, val screen: Screen?, val visible: Boolean = true)

/** One tab of the main menu (was a fragment): two buttons per row, the hint bar at the bottom. */
@Immutable
data class HomePage(
    /** App bar icon while the tab is shown; null keeps the previous one (custom tab, as before). */
    @DrawableRes val icon: Int?,
    val buttons: List<HomeButton>,
    /** The grey hint bar at the bottom, if the tab has one. */
    @StringRes val hint: Int? = null,
)

/** The four tabs with the buttons of `fragment_main`, `_technical`, `_experimental`, `_custom`. */
object HomeMenu {
    private fun button(@StringRes title: Int, @DrawableRes icon: Int, screen: Screen, visible: Boolean = true) =
        HomeButton(Label.Res(title), icon, screen, visible)

    fun main() = HomePage(
        icon = R.mipmap.ic_launcher,
        buttons = listOf(
            button(R.string.button_Consumption, R.drawable.button_consumption, Screen.Consumption),
            button(R.string.button_Charging, R.drawable.button_charge, Screen.Charging),
            button(R.string.button_Battery, R.drawable.button_battery, Screen.Battery),
            button(R.string.button_Driving, R.drawable.button_drive, Screen.Driving),
            button(R.string.button_Climate, R.drawable.button_climate, Screen.ClimaTech),
            button(R.string.button_Braking, R.drawable.button_brake, Screen.Braking),
            button(R.string.button_Summary, R.drawable.button_dash, Screen.Summary),
            button(R.string.button_speedcontrol, R.drawable.button_speedcam, Screen.Speedcontrol),
        ),
        hint = R.string.help_Main,
    )

    /** Tires are hidden on a ZOE phase 2 (as `TechnicalFragment`). */
    fun technical(car: Car) = HomePage(
        icon = R.drawable.fragment_technical,
        buttons = listOf(
            button(R.string.button_Charging, R.drawable.button_charge, Screen.ChargingTech),
            button(R.string.button_DtcReadout, R.drawable.button_attention, Screen.Dtc),
            button(R.string.button_ChargingGraphs, R.drawable.button_charging_graphs, Screen.ChargingGraph),
            button(R.string.button_Firmware, R.drawable.button_firmware, Screen.Firmware),
            button(R.string.button_ChargingPrediction, R.drawable.button_prediction, Screen.Prediction),
            button(R.string.button_ElmTesting, R.drawable.button_elm327, Screen.ElmTest),
            button(R.string.button_chargingHistory, R.drawable.button_charginghist, Screen.ChargingHist),
            button(R.string.button_AuxBatt, R.drawable.button_auxbat, Screen.AuxBattTech),
            button(R.string.button_HeatmapTemperature, R.drawable.button_batterytemp, Screen.HeatmapBatcomp),
            button(R.string.button_HeatmapVoltage, R.drawable.button_lightning, Screen.HeatmapCellvoltage),
            button(R.string.button_Range, R.drawable.button_range, Screen.Range),
            button(R.string.button_AllData, R.drawable.button_alldata, Screen.AllData),
            button(R.string.button_LeakCurrents, R.drawable.button_leak, Screen.LeakCurrents),
            button(R.string.button_Tires, R.drawable.button_tire, Screen.Tires, visible = car != Car.ZOE_PH2),
        ),
    )

    /** The field test only in non-release builds, the expert mode only in debug builds. */
    fun experimental(branch: String = BuildConfig.BRANCH) = HomePage(
        icon = R.drawable.fragment_experimental,
        buttons = listOf(
            button(R.string.button_Dash, R.drawable.button_dash, Screen.Dash),
            button(R.string.button_Research, R.drawable.button_microscope, Screen.Research),
            HomeButton(Label.Text("Field test"), R.drawable.button_test, Screen.FieldTest, visible = branch != "master"),
            HomeButton(Label.Text("T III Ph2 test"), R.drawable.button_test, Screen.TwingoTest),
            HomeButton(Label.Text("Tw test"), R.drawable.button_test, Screen.TwizyTest),
            button(R.string.button_ExpertMode, R.drawable.button_test, Screen.Expert, visible = BuildConfig.DEBUG),
            button(R.string.button_ServiceReports, R.drawable.button_test, Screen.ServiceReports, visible = BuildConfig.DEBUG),
            button(R.string.button_Ddt, R.drawable.button_test, Screen.Ddt, visible = BuildConfig.DEBUG),
            button(R.string.button_BusRecorder, R.drawable.button_microscope, Screen.BusRecorder, visible = BuildConfig.DEBUG),
        ),
        hint = R.string.help_Experimental,
    )

    /** The buttons chosen in "Configure custom fragment": 14 places, unused ones empty. */
    fun custom(selected: List<CatalogScreen>) = HomePage(
        icon = null,
        buttons = (0 until CustomTabSelection.MAX_BUTTONS).map { i ->
            val a = selected.getOrNull(i)
            if (a == null) {
                HomeButton(Label.Text(""), R.drawable.button_test, null, visible = false)
            } else {
                HomeButton(Label.Text(a.label()), a.icon, a.screen)
            }
        },
    )
}
