package lu.fisch.canze.ui.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.R
import lu.fisch.canze.activities.AllDataActivity
import lu.fisch.canze.activities.AuxBattTechActivity
import lu.fisch.canze.activities.BatteryActivity
import lu.fisch.canze.activities.BrakingActivity
import lu.fisch.canze.activities.ChargingActivity
import lu.fisch.canze.activities.ChargingGraphActivity
import lu.fisch.canze.activities.ChargingHistActivity
import lu.fisch.canze.activities.ChargingTechActivity
import lu.fisch.canze.activities.ClimaTechActivity
import lu.fisch.canze.activities.ConsumptionActivity
import lu.fisch.canze.activities.DashActivity
import lu.fisch.canze.activities.DrivingActivity
import lu.fisch.canze.activities.DtcActivity
import lu.fisch.canze.activities.ElmTestActivity
import lu.fisch.canze.activities.FieldTestActivity
import lu.fisch.canze.activities.FirmwareActivity
import lu.fisch.canze.activities.HeatmapBatcompActivity
import lu.fisch.canze.activities.HeatmapCellvoltageActivity
import lu.fisch.canze.activities.LeakCurrentsActivity
import lu.fisch.canze.activities.PredictionActivity
import lu.fisch.canze.activities.RangeActivity
import lu.fisch.canze.activities.ResearchActivity
import lu.fisch.canze.activities.SpeedcontrolActivity
import lu.fisch.canze.activities.SummaryActivity
import lu.fisch.canze.activities.TiresActivity
import lu.fisch.canze.activities.TwingoTestActivity
import lu.fisch.canze.activities.TwizyTestActivity
import lu.fisch.canze.classes.Activity
import lu.fisch.canze.domain.car.Car

/** A label from a string resource or a fixed text. */
sealed interface Label {
    data class Res(@StringRes val id: Int) : Label

    data class Text(val text: String) : Label
}

/**
 * One button of the main menu. [activity] is the screen it opens (Compose or old activity, see
 * `ScreenIntents`); an invisible button keeps its place in the grid, as `View.INVISIBLE` did.
 */
data class HomeButton(val label: Label, @DrawableRes val icon: Int, val activity: Class<*>?, val visible: Boolean = true)

/** One tab of the main menu (was a fragment): two buttons per row, the hint bar at the bottom. */
data class HomePage(
    /** App bar icon while the tab is shown; null keeps the previous one (custom tab, as before). */
    @DrawableRes val icon: Int?,
    val buttons: List<HomeButton>,
    /** The grey hint bar at the bottom, if the tab has one. */
    @StringRes val hint: Int? = null,
    /** The news line under the buttons (main tab). */
    val showNews: Boolean = false,
)

/** The four tabs with the buttons of `fragment_main`, `_technical`, `_experimental`, `_custom`. */
object HomeMenu {
    private fun button(@StringRes title: Int, @DrawableRes icon: Int, activity: Class<*>, visible: Boolean = true) =
        HomeButton(Label.Res(title), icon, activity, visible)

    fun main() = HomePage(
        icon = R.mipmap.ic_launcher,
        buttons = listOf(
            button(R.string.button_Consumption, R.drawable.button_consumption, ConsumptionActivity::class.java),
            button(R.string.button_Charging, R.drawable.button_charge, ChargingActivity::class.java),
            button(R.string.button_Battery, R.drawable.button_battery, BatteryActivity::class.java),
            button(R.string.button_Driving, R.drawable.button_drive, DrivingActivity::class.java),
            button(R.string.button_Climate, R.drawable.button_climate, ClimaTechActivity::class.java),
            button(R.string.button_Braking, R.drawable.button_brake, BrakingActivity::class.java),
            button(R.string.button_Summary, R.drawable.button_dash, SummaryActivity::class.java),
            button(R.string.button_speedcontrol, R.drawable.button_speedcam, SpeedcontrolActivity::class.java),
        ),
        hint = R.string.help_Main,
        showNews = true,
    )

    /** Tires are hidden on a ZOE phase 2 (as `TechnicalFragment`). */
    fun technical(car: Car) = HomePage(
        icon = R.drawable.fragment_technical,
        buttons = listOf(
            button(R.string.button_Charging, R.drawable.button_charge, ChargingTechActivity::class.java),
            button(R.string.button_DtcReadout, R.drawable.button_attention, DtcActivity::class.java),
            button(R.string.button_ChargingGraphs, R.drawable.button_charging_graphs, ChargingGraphActivity::class.java),
            button(R.string.button_Firmware, R.drawable.button_firmware, FirmwareActivity::class.java),
            button(R.string.button_ChargingPrediction, R.drawable.button_prediction, PredictionActivity::class.java),
            button(R.string.button_ElmTesting, R.drawable.button_elm327, ElmTestActivity::class.java),
            button(R.string.button_chargingHistory, R.drawable.button_charginghist, ChargingHistActivity::class.java),
            button(R.string.button_AuxBatt, R.drawable.button_auxbat, AuxBattTechActivity::class.java),
            button(R.string.button_HeatmapTemperature, R.drawable.button_batterytemp, HeatmapBatcompActivity::class.java),
            button(R.string.button_HeatmapVoltage, R.drawable.button_lightning, HeatmapCellvoltageActivity::class.java),
            button(R.string.button_Range, R.drawable.button_range, RangeActivity::class.java),
            button(R.string.button_AllData, R.drawable.button_alldata, AllDataActivity::class.java),
            button(R.string.button_LeakCurrents, R.drawable.button_leak, LeakCurrentsActivity::class.java),
            button(R.string.button_Tires, R.drawable.button_tire, TiresActivity::class.java, visible = car != Car.ZOE_PH2),
        ),
    )

    /** The field test only in non-release builds; the sixth place stays empty. */
    fun experimental(branch: String = BuildConfig.BRANCH) = HomePage(
        icon = R.drawable.fragment_experimental,
        buttons = listOf(
            button(R.string.button_Dash, R.drawable.button_dash, DashActivity::class.java),
            button(R.string.button_Research, R.drawable.button_microscope, ResearchActivity::class.java),
            HomeButton(Label.Text("Field test"), R.drawable.button_test, FieldTestActivity::class.java, visible = branch != "master"),
            HomeButton(Label.Text("T III Ph2 test"), R.drawable.button_test, TwingoTestActivity::class.java),
            HomeButton(Label.Text("Tw test"), R.drawable.button_test, TwizyTestActivity::class.java),
            HomeButton(Label.Text(""), R.drawable.button_test, null, visible = false),
        ),
        hint = R.string.help_Experimental,
    )

    /** The buttons chosen in "Configure custom fragment": 14 places, unused ones empty. */
    fun custom(selected: List<Activity?>) = HomePage(
        icon = null,
        buttons = (0 until CUSTOM_BUTTONS).map { i ->
            val a = selected.getOrNull(i)
            if (a == null) {
                HomeButton(Label.Text(""), R.drawable.button_test, null, visible = false)
            } else {
                HomeButton(Label.Text(a.title), a.drawable, a.classOf)
            }
        },
    )

    const val CUSTOM_BUTTONS = 14
}
