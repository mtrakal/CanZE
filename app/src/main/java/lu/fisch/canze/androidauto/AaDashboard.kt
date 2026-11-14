package lu.fisch.canze.androidauto

import androidx.annotation.StringRes
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.domain.battery.BatteryStatus
import lu.fisch.canze.ui.battery.BatteryState
import lu.fisch.canze.ui.charging.ChargingState
import lu.fisch.canze.ui.driving.DrivingEco
import lu.fisch.canze.ui.driving.DrivingState
import lu.fisch.canze.ui.driving.TripDisplay
import lu.fisch.canze.ui.modern.ecoStateLabelRes
import lu.fisch.canze.ui.modern.formatPowerKw

/** A row of an Android Auto pane: the value as its [title] (read at a glance), what it is as [text]. */
data class AaRow(val title: String, @StringRes val text: Int)

/** An Android Auto dashboard (plan 3, canvas export 4): its [title] and its rows, the most important first. */
data class AaPane(@StringRes val title: Int, val rows: List<AaRow>)

/**
 * The three Android Auto dashboards built from the states of the phone screens, so both show the
 * same values (spec: the domain model is the source, not the SIDs). The host shows about four rows
 * while driving: the order matters. Pure Kotlin, the screen turns it into templates.
 */
object AaDashboard {
    private const val DASH = "-"

    /** Eco state (smoothed power), instant consumption, usable SOC, range, trip consumption, distance to destination. */
    fun driving(state: DrivingState, eco: DrivingEco): AaPane = AaPane(
        R.string.button_Driving,
        listOf(
            AaRow(formatPowerKw(eco.smoothedKw), ecoStateLabelRes(eco.state)),
            AaRow(state.consumption, R.string.label_InstantConsumption),
            AaRow(state.stateOfCharge, R.string.label_UserSOC),
            AaRow(state.rangeEstimate, R.string.label_Range),
            AaRow((state.trip as? TripDisplay.Values)?.consumption ?: DASH, R.string.label_TripConsumption),
            AaRow(state.distanceToDestination, R.string.label_DistToDest),
        ),
    )

    /** Usable and real SOC, state of health, the cell voltage range and the mean module temperature. */
    fun battery(state: BatteryState): AaPane {
        val status = state.status
        return AaPane(
            R.string.button_Battery,
            listOf(
                AaRow(number("%.1f", status?.userStateOfCharge), R.string.label_UserSOC),
                AaRow(number("%.1f", status?.realStateOfCharge), R.string.label_RealSOC),
                AaRow(number("%.0f", status?.stateOfHealth), R.string.label_SOH),
                AaRow(cellRange(status), R.string.aa_cell_voltage_range),
                AaRow(number("%.1f", status?.moduleTemperatures?.filter { it.isFinite() }?.takeIf { it.isNotEmpty() }?.average()), R.string.label_HvTemp),
            ),
        )
    }

    /** DC power, usable SOC, range, available charging power, mean battery temperature. */
    fun charging(state: ChargingState): AaPane = AaPane(
        R.string.button_Charging,
        listOf(
            AaRow(state.dcPower, R.string.label_DcPwr),
            AaRow(state.userSoc, R.string.label_UserSOC),
            AaRow(state.range, R.string.label_Range),
            AaRow(state.availableChargingPower, R.string.label_AvChPwr),
            AaRow(state.hvTemperature, R.string.label_HvTemp),
        ),
    )

    /** "3.842 – 3.861" (V) from the finite cell voltages; "-" without any. */
    private fun cellRange(status: BatteryStatus?): String {
        val cells = status?.cellVoltages?.filter { it.isFinite() && it > 0 }.orEmpty()
        if (cells.isEmpty()) return DASH
        return number("%.3f", cells.min()) + " – " + number("%.3f", cells.max())
    }

    private fun number(pattern: String, value: Double?): String =
        value?.takeIf { it.isFinite() }?.let { String.format(Locale.getDefault(), pattern, it) } ?: DASH
}
