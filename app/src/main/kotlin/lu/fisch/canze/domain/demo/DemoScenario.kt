package lu.fisch.canze.domain.demo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import lu.fisch.canze.classes.Sid

/**
 * The made-up car of the demo mode: a drive of 10 minute laps (a stop at the lights, then town and
 * country road), its power, torques, state of charge and the values around it at [timeMs] (ms since
 * the demo started; [DemoDrive]). [value] gives the physical value of a field (in its unit, km based); fields it
 * does not know get a steady value by their unit. Nothing here is stored.
 */
object DemoScenario {

    /** The value of the field [sid] with [unit] at [timeMs]; null: no idea, let the caller pick one in the field's range. */
    fun value(sid: String, unit: String, timeMs: Long): Double? {
        val t = timeMs / DemoDrive.MS_PER_S
        return known(sid, t) ?: byPrefix(sid, t) ?: byUnit(sid, unit.lowercase().trim(), t)
    }

    /** The fields of the drive; discharging is a negative battery current (DcPowerOut = -U·I). */
    private fun known(sid: String, t: Double): Double? = when (sid) {
        Sid.RealSpeed -> DemoDrive.speed(t)
        Sid.TractionBatteryVoltage -> DemoDrive.voltage(t)
        Sid.TractionBatteryCurrent -> -DemoDrive.power(t) * DemoDrive.W_PER_KW / DemoDrive.voltage(t)
        Sid.UserSoC -> DemoDrive.userSoc(t)
        Sid.RealSoC -> DemoDrive.userSoc(t) + REAL_SOC_ABOVE
        Sid.SOH -> SOH
        Sid.Pedal -> (max(0.0, DemoDrive.acceleration(t)) * PEDAL_PER_ACCEL + DemoDrive.speed(t) * PEDAL_PER_KMH).coerceIn(0.0, PEDAL_MAX)
        Sid.MeanEffectiveTorque -> max(0.0, DemoDrive.wheelTorque(t))
        Sid.DriverBrakeWheel_Torque_Request -> max(0.0, -DemoDrive.wheelTorque(t))
        Sid.ElecBrakeWheelsTorqueApplied -> max(0.0, -DemoDrive.wheelTorque(t)) * ELECTRIC_BRAKE_SHARE
        Sid.HydraulicTorqueRequest -> max(0.0, -DemoDrive.wheelTorque(t)) * (1 - ELECTRIC_BRAKE_SHARE)
        Sid.TotalPotentialResistiveWheelsTorque -> -(POTENTIAL_BRAKE_NM + DemoDrive.speed(t) * POTENTIAL_PER_KMH)
        Sid.AvailableEnergy -> DemoDrive.userSoc(t) * USABLE_KWH / PERCENT
        Sid.RangeEstimate -> DemoDrive.userSoc(t) * RANGE_PER_SOC
        Sid.AverageConsumption -> AVERAGE_CONSUMPTION
        Sid.WorstAverageConsumption -> WORST_CONSUMPTION
        Sid.BestAverageConsumption -> BEST_CONSUMPTION
        Sid.HvTemp, Sid.AverageBatteryTemperature -> BATTERY_C + sin(t / TEMP_PERIOD_S)
        Sid.MaxCharge -> MAX_CHARGE_KW
        Sid.AvailableChargingPower -> AVAILABLE_CHARGE_KW
        Sid.ChargingPower, Sid.ACPilotAmps, Sid.PlugConnected -> 0.0
        Sid.Aux12V, Sid.VoltageUnderLoad -> AUX_V
        Sid.Aux12A, Sid.CurrentUnderLoad -> AUX_A
        Sid.DcLoad -> DC_LOAD
        Sid.EVC_Odometer, Sid.HvKilometers -> ODOMETER_KM + t * DemoDrive.CRUISE_KMH / DemoDrive.S_PER_H
        Sid.TripMeterB -> TRIP_KM + t * DemoDrive.CRUISE_KMH / DemoDrive.S_PER_H
        Sid.TripEnergyB -> TRIP_KWH + t * DemoDrive.CRUISE_KMH / DemoDrive.S_PER_H * AVERAGE_CONSUMPTION / PERCENT
        else -> null
    }

    /** The cell voltages and module temperatures of the battery: a little spread around the mean. */
    private fun byPrefix(sid: String, t: Double): Double? = when {
        isCell(sid) -> CELL_V + spread(sid) * CELL_SPREAD_V - DemoDrive.power(t) * CELL_SAG_PER_KW
        sid.startsWith(Sid.Preamble_CompartmentTemperatures) -> BATTERY_C + spread(sid) * MODULE_SPREAD_C
        else -> null
    }

    private fun isCell(sid: String) = sid.startsWith(Sid.Preamble_CellVoltages1) || sid.startsWith(Sid.Preamble_CellVoltages2)

    /** A value for a field nobody told us about, by its unit: the drive, or a steady value with a slow wobble so plots move. */
    private fun byUnit(sid: String, unit: String, t: Double): Double? = when (unit) {
        "km/h", "mi/h" -> DemoDrive.speed(t)
        "kw" -> DemoDrive.power(t)
        "rpm" -> DemoDrive.speed(t) * RPM_PER_KMH
        else -> steady(unit)?.let { it * (1 + WOBBLE * sin(t / WOBBLE_PERIOD_S + spread(sid) * PI)) }
    }

    /** A plausible steady value of a field in [unit]; null for a unit we cannot guess. */
    private fun steady(unit: String): Double? = when {
        unit == "%" -> PERCENT_DEFAULT
        unit == "°c" || unit == "c" || unit == "degc" -> CELSIUS_DEFAULT
        unit == "v" -> AUX_V
        unit == "mv" -> CELL_V * MV_PER_V
        unit == "a" -> AUX_A
        unit == "kwh" -> AVAILABLE_KWH_DEFAULT
        unit == "nm" -> TORQUE_DEFAULT
        unit == "bar" -> TIRE_BAR
        unit == "mbar" -> TIRE_BAR * MBAR_PER_BAR
        unit.startsWith("kwh/") -> AVERAGE_CONSUMPTION
        unit == "km" || unit == "mi" -> RANGE_DEFAULT
        unit == "min" -> MINUTES_DEFAULT
        unit == "s" -> SECONDS_DEFAULT
        else -> null
    }

    /** -1 to 1, fixed per field: how far this cell or module is from the mean. */
    private fun spread(sid: String): Double = (abs(sid.hashCode()) % SPREAD_STEPS) / (SPREAD_STEPS / 2.0) - 1

    private const val REAL_SOC_ABOVE = 3.5
    private const val SOH = 94.0
    private const val PEDAL_PER_ACCEL = 12.0
    private const val PEDAL_PER_KMH = 0.25
    private const val PEDAL_MAX = 100.0
    private const val ELECTRIC_BRAKE_SHARE = 0.85
    private const val POTENTIAL_BRAKE_NM = 600.0
    private const val POTENTIAL_PER_KMH = 3.0
    private const val USABLE_KWH = 41.0
    private const val PERCENT = 100.0
    private const val RANGE_PER_SOC = 2.6
    private const val AVERAGE_CONSUMPTION = 15.2
    private const val WORST_CONSUMPTION = 19.8
    private const val BEST_CONSUMPTION = 12.1
    private const val BATTERY_C = 24.0
    private const val TEMP_PERIOD_S = 300.0
    private const val MAX_CHARGE_KW = 38.5
    private const val AVAILABLE_CHARGE_KW = 22.0
    private const val AUX_V = 14.1
    private const val AUX_A = 6.0
    private const val DC_LOAD = 35.0
    private const val ODOMETER_KM = 45210.0
    private const val TRIP_KM = 42.6
    private const val TRIP_KWH = 6.8
    private const val CELL_V = 3.85
    private const val CELL_SPREAD_V = 0.01
    private const val CELL_SAG_PER_KW = 0.002
    private const val MODULE_SPREAD_C = 1.5
    private const val WOBBLE = 0.05
    private const val WOBBLE_PERIOD_S = 40.0
    private const val PERCENT_DEFAULT = 50.0
    private const val CELSIUS_DEFAULT = 22.0
    private const val MV_PER_V = 1000.0
    private const val AVAILABLE_KWH_DEFAULT = 25.0
    private const val TORQUE_DEFAULT = 100.0
    private const val RPM_PER_KMH = 100.0
    private const val TIRE_BAR = 2.4
    private const val MBAR_PER_BAR = 1000.0
    private const val RANGE_DEFAULT = 150.0
    private const val MINUTES_DEFAULT = 30.0
    private const val SECONDS_DEFAULT = 10.0
    private const val SPREAD_STEPS = 200
}
