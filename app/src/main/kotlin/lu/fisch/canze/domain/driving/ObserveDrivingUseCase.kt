package lu.fisch.canze.domain.driving

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import lu.fisch.canze.domain.obd.ObdRepository

/**
 * The values of the driving screen. null: no value has come yet (or the car has not the field), so
 * the screen keeps what it showed before; NaN is a value (the field had no valid data).
 * Distances and speeds are in the unit of the settings (the fields convert them in miles mode).
 */
data class DrivingValues(
    val dcPowerOut: Double? = null,
    val pedal: Double? = null,
    val totalPositiveTorque: Double? = null,
    val totalNegativeTorque: Double? = null,
    val totalPotentialResistiveWheelsTorque: Double? = null,
    val realSpeed: Double? = null,
    val stateOfCharge: Double? = null,
    val rangeEstimate: Double? = null,
    val odometer: Double? = null,
    val tripMeterB: Double? = null,
    val tripEnergyB: Double? = null,
    /** The ECO button of the car: 1 on (power and heating limited), 0 off; null for cars without the field. */
    val ecoMode: Double? = null,
)

/**
 * Where the trip consumption of the driving screen starts: the odometer at the reset minus trip
 * meter B, and trip meter B distance and energy at the reset (stored in the settings).
 */
data class TripStart(val savedTripStart: Float = 0f, val startDistance: Float = -1f, val startEnergy: Float = -1f)

/** The fields of `DrivingActivity.initListeners` at its intervals. */
class ObserveDrivingUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<DrivingValues> = combine(
        obd.observe(FAST_FIELDS, INTERVAL_FAST),
        obd.observe(BATTERY_FIELDS, INTERVAL_BATTERY),
        obd.observe(TRIP_FIELDS, INTERVAL_TRIP),
        obd.observe(ECO_MODE_FIELDS, INTERVAL_ECO_MODE),
    ) { fast, battery, trip, ecoMode ->
        DrivingValues(
            dcPowerOut = fast[DC_POWER_OUT],
            pedal = fast[PEDAL],
            totalPositiveTorque = fast[TOTAL_POSITIVE_TORQUE],
            totalNegativeTorque = fast[TOTAL_NEGATIVE_TORQUE],
            totalPotentialResistiveWheelsTorque = fast[TOTAL_POTENTIAL_RESISTIVE_WHEELS_TORQUE],
            realSpeed = fast[REAL_SPEED],
            stateOfCharge = battery[SOC],
            rangeEstimate = battery[RANGE_ESTIMATE],
            odometer = trip[EVC_ODOMETER],
            tripMeterB = trip[TRIP_METER_B],
            tripEnergyB = trip[TRIP_ENERGY_B],
            ecoMode = ecoMode[ECO_MODE],
        )
    }

    companion object {
        /** `Sid.DcPowerOut`. */
        const val DC_POWER_OUT = "800.6109.24"

        /** `Sid.Pedal`. */
        const val PEDAL = "186.40"

        /** `Sid.TotalPositiveTorque`. */
        const val TOTAL_POSITIVE_TORQUE = "800.610b.24"

        /** `Sid.TotalNegativeTorque`. */
        const val TOTAL_NEGATIVE_TORQUE = "800.610c.24"

        /** `Sid.TotalPotentialResistiveWheelsTorque`. */
        const val TOTAL_POTENTIAL_RESISTIVE_WHEELS_TORQUE = "1f8.16"

        /** `Sid.RealSpeed`. */
        const val REAL_SPEED = "5d7.0"

        /** `Sid.SoC`. */
        const val SOC = "42e.0"

        /** `Sid.RangeEstimate`. */
        const val RANGE_ESTIMATE = "654.42"

        /** `Sid.EVC_Odometer`. */
        const val EVC_ODOMETER = "7ec.622006.24"

        /** `Sid.TripMeterB`. */
        const val TRIP_METER_B = "7ec.6233de.24"

        /** `Sid.TripEnergyB`. */
        const val TRIP_ENERGY_B = "7ec.6233dd.24"

        /**
         * The eco mode request of the EVC (Ph1 and Spring `223446`, Ph2 `2222BD`), set by the ECO button.
         * Every field file must define it (`_FieldsAlt.csv` is the one used with an ELM327 on a Ph1).
         */
        const val ECO_MODE = "7ec.623446.31"

        /** Polling intervals of `DrivingActivity` (ms). */
        const val INTERVAL_FAST = 0
        const val INTERVAL_BATTERY = 7_200
        const val INTERVAL_TRIP = 6_000

        /** The ECO badge follows the button within a couple of seconds. */
        const val INTERVAL_ECO_MODE = 2_000

        val FAST_FIELDS = listOf(
            DC_POWER_OUT,
            PEDAL,
            TOTAL_POSITIVE_TORQUE,
            TOTAL_NEGATIVE_TORQUE,
            TOTAL_POTENTIAL_RESISTIVE_WHEELS_TORQUE,
            REAL_SPEED,
        )
        val BATTERY_FIELDS = listOf(SOC, RANGE_ESTIMATE)
        val TRIP_FIELDS = listOf(EVC_ODOMETER, TRIP_METER_B, TRIP_ENERGY_B)
        val ECO_MODE_FIELDS = listOf(ECO_MODE)
    }
}
