package lu.fisch.canze.ui.reports

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.domain.reports.AuxReport
import lu.fisch.canze.domain.reports.AuxVerdict
import lu.fisch.canze.domain.reports.BatteryReport
import lu.fisch.canze.domain.reports.ChargingCheckReport
import lu.fisch.canze.domain.reports.OdometerReport
import lu.fisch.canze.domain.reports.OdometerVerdict
import lu.fisch.canze.domain.reports.SohVerdict
import lu.fisch.canze.domain.reports.SpreadVerdict

/** A line of a report: what, the value, and a verdict ("" for none). */
@Immutable
data class ReportRow(val label: String, val value: String, val note: String = "")

/** The report as plain text for the clipboard. */
fun reportText(title: String, rows: List<ReportRow>): String = buildString {
    appendLine("CanZE: $title")
    for (row in rows) {
        append(row.label).append(": ").append(row.value)
        if (row.note.isNotEmpty()) append(" (").append(row.note).append(')')
        appendLine()
    }
}

@Composable
internal fun batteryRows(report: BatteryReport): List<ReportRow> {
    val none = stringResource(R.string.reports_no_value)
    val cellsRead = report.cells.isNotEmpty()
    return listOf(
        ReportRow(stringResource(R.string.reports_soh), number(report.stateOfHealth, 0, "%", none), sohNote(report.sohVerdict)),
        ReportRow(stringResource(R.string.reports_real_soc), number(report.realSoc, 1, "%", none)),
        ReportRow(stringResource(R.string.reports_pack_voltage), number(report.packVoltage, 1, "V", none)),
        ReportRow(stringResource(R.string.reports_cells_read), "${report.cells.size} / ${report.cellCount}"),
        ReportRow(
            stringResource(R.string.reports_cell_min_max),
            if (cellsRead) "${number(report.cellMin, CELL_DECIMALS, "", none)} / ${number(report.cellMax, CELL_DECIMALS, "V", none)}" else none,
        ),
        ReportRow(stringResource(R.string.reports_cell_spread), number(report.spreadMv, 0, "mV", none), spreadNote(report.spreadVerdict)),
        ReportRow(stringResource(R.string.reports_balancing), report.balancingCells.toString()),
        ReportRow(stringResource(R.string.reports_max_charge_power), number(report.maxChargePower, 1, "kW", none)),
        ReportRow(stringResource(R.string.reports_avg_temperature), number(report.averageTemperature, 0, "°C", none)),
        ReportRow(stringResource(R.string.reports_battery_km), number(report.batteryKm, 0, "km", none)),
        ReportRow(stringResource(R.string.reports_lifetime_kwh), number(report.lifetimeKwh, 0, "kWh", none)),
        ReportRow(
            stringResource(R.string.reports_charges),
            "${number(report.fullCharges, 0, "", none)} / ${number(report.partialCharges, 0, "", none)}",
        ),
        ReportRow(stringResource(R.string.reports_serial), report.serial.ifEmpty { none }),
    )
}

@Composable
internal fun auxRows(report: AuxReport): List<ReportRow> {
    val none = stringResource(R.string.reports_no_value)
    val note = when (report.verdict) {
        AuxVerdict.CHARGING -> stringResource(R.string.reports_aux_charging)
        AuxVerdict.RESTING_OK -> stringResource(R.string.reports_aux_resting)
        AuxVerdict.LOW -> stringResource(R.string.reports_aux_low)
        AuxVerdict.CRITICAL -> stringResource(R.string.reports_aux_critical)
        AuxVerdict.UNKNOWN -> ""
    }
    return listOf(
        ReportRow(stringResource(R.string.reports_aux_voltage), number(report.voltage, 2, "V", none), note),
        ReportRow(stringResource(R.string.reports_dcdc_voltage), number(report.dcDcVoltage, 1, "V", none)),
        ReportRow(stringResource(R.string.reports_dcdc_current), number(report.dcDcCurrent, 0, "A", none)),
        ReportRow(stringResource(R.string.reports_dcdc_load), number(report.dcDcLoad, 0, "%", none)),
        ReportRow(stringResource(R.string.reports_voltage_setpoint), number(report.voltageSetpoint, 2, "V", none)),
    )
}

@Composable
internal fun odometerRows(report: OdometerReport): List<ReportRow> {
    val none = stringResource(R.string.reports_no_value)
    val verdict = when (report.verdict) {
        OdometerVerdict.AGREE -> stringResource(R.string.reports_odometer_agree)
        OdometerVerdict.MILES_AS_KM -> stringResource(R.string.reports_odometer_miles_as_km)
        OdometerVerdict.KM_AS_MILES -> stringResource(R.string.reports_odometer_km_as_miles)
        OdometerVerdict.CLUSTER_HIGHER -> stringResource(R.string.reports_odometer_higher)
        OdometerVerdict.CLUSTER_LOWER -> stringResource(R.string.reports_odometer_lower)
        OdometerVerdict.UNKNOWN -> ""
    }
    val unit = when (report.miles) {
        true -> stringResource(R.string.reports_unit_miles)
        false -> stringResource(R.string.reports_unit_km)
        null -> none
    }
    val difference = report.difference
    return listOf(
        ReportRow(stringResource(R.string.reports_evc_km), number(report.evcKm, 0, "km", none)),
        ReportRow(stringResource(R.string.reports_cluster_km), number(report.clusterKm, 0, "km", none), verdict),
        ReportRow(stringResource(R.string.reports_difference), (if (difference > 0) "+" else "") + number(difference, 0, "km", none)),
        ReportRow(stringResource(R.string.reports_unit), unit),
        ReportRow(stringResource(R.string.reports_battery_km), number(report.batteryKm, 0, "km", none)),
        ReportRow(stringResource(R.string.reports_before_abs_to_cluster), number(report.beforeAbsToClusterKm, 0, "km", none)),
        ReportRow(stringResource(R.string.reports_before_cluster_to_abs), number(report.beforeClusterToAbsKm, 0, "km", none)),
    )
}

@Composable
internal fun chargingRows(report: ChargingCheckReport): List<ReportRow> {
    val summary = if (report.clean) {
        stringResource(R.string.reports_charging_clean)
    } else {
        pluralStringResource(R.plurals.reports_charging_faults, report.faults, report.faults)
    }
    return report.ecus.map { ecu ->
        val failure = ecu.failure
        when {
            failure != null -> ReportRow(ecu.mnemonic, stringResource(R.string.reports_charging_no_answer), failure)

            ecu.dtcs.isEmpty() -> ReportRow(ecu.mnemonic, stringResource(R.string.reports_charging_ok))

            else -> ReportRow(
                ecu.mnemonic,
                pluralStringResource(R.plurals.reports_charging_faults, ecu.dtcs.size, ecu.dtcs.size),
                ecu.dtcs.joinToString("\n") { "${it.displayCode} ${it.description}" },
            )
        }
    } + ReportRow(stringResource(R.string.reports_charging_summary), summary)
}

@Composable
@ReadOnlyComposable
private fun sohNote(verdict: SohVerdict): String = when (verdict) {
    SohVerdict.GOOD -> stringResource(R.string.reports_soh_good)
    SohVerdict.FAIR -> stringResource(R.string.reports_soh_fair)
    SohVerdict.DEGRADED -> stringResource(R.string.reports_soh_degraded)
    SohVerdict.UNKNOWN -> ""
}

@Composable
@ReadOnlyComposable
private fun spreadNote(verdict: SpreadVerdict): String = when (verdict) {
    SpreadVerdict.EXCELLENT -> stringResource(R.string.reports_spread_excellent)
    SpreadVerdict.ACCEPTABLE -> stringResource(R.string.reports_spread_acceptable)
    SpreadVerdict.HIGH -> stringResource(R.string.reports_spread_high)
    SpreadVerdict.UNKNOWN -> ""
}

/** [value] with [decimals] and [unit], [none] for NaN. */
fun number(value: Double, decimals: Int, unit: String, none: String): String {
    if (value.isNaN()) return none
    val text = String.format(Locale.getDefault(), "%.${decimals}f", value)
    return if (unit.isEmpty()) text else "$text $unit"
}

private const val CELL_DECIMALS = 3
