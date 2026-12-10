package lu.fisch.canze.domain.auxbatt

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import lu.fisch.canze.domain.obd.ObdRepository

/** The 12 V battery values. A value is NaN while the car has not sent it yet. */
@Immutable
data class AuxBattValues(
    /** Voltage (V) and current (A) of the 12 V battery, DC-DC converter load (%). */
    val voltage: Double,
    val current: Double,
    val dcDcLoad: Double,
    /** Index into the vehicle state list. */
    val vehicleState: Double,
    /** Voltage and current measured by the battery current sensor. */
    val voltageUnderLoad: Double,
    val currentUnderLoad: Double,
    /** Index into the replacement advice list. */
    val auxStatus: Double,
)

/**
 * The fields of `AuxBattTechActivity` at its intervals: voltage every 2 s, current, DC-DC load
 * and status every second, vehicle state at the frame rate, the values under load every 6 s.
 * (Its time plot polls voltage and vehicle state at the frame rate itself.)
 */
class ObserveAuxBattUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<AuxBattValues> = combine(
        obd.observe(listOf(VOLTAGE), INTERVAL_VOLTAGE),
        obd.observe(listOf(CURRENT, DC_DC_LOAD, AUX_STATUS), INTERVAL_FAST),
        obd.observe(listOf(VEHICLE_STATE), ObdRepository.INTERVAL_FRAME_RATE),
        obd.observe(listOf(VOLTAGE_UNDER_LOAD, CURRENT_UNDER_LOAD), INTERVAL_UNDER_LOAD),
    ) { voltage, fast, state, load ->
        AuxBattValues(
            voltage = voltage[VOLTAGE] ?: Double.NaN,
            current = fast[CURRENT] ?: Double.NaN,
            dcDcLoad = fast[DC_DC_LOAD] ?: Double.NaN,
            vehicleState = state[VEHICLE_STATE] ?: Double.NaN,
            voltageUnderLoad = load[VOLTAGE_UNDER_LOAD] ?: Double.NaN,
            currentUnderLoad = load[CURRENT_UNDER_LOAD] ?: Double.NaN,
            auxStatus = fast[AUX_STATUS] ?: Double.NaN,
        )
    }

    companion object {
        const val VOLTAGE = "7ec.622005.24"
        const val CURRENT = "1fd.0"
        const val DC_DC_LOAD = "7ec.623028.24"
        const val AUX_STATUS = "638.37"
        const val VEHICLE_STATE = "35c.5"
        const val VOLTAGE_UNDER_LOAD = "7ec.623485.24"
        const val CURRENT_UNDER_LOAD = "7ec.623484.24"

        const val INTERVAL_VOLTAGE = 2_000
        const val INTERVAL_FAST = 1_000
        const val INTERVAL_UNDER_LOAD = 6_000
    }
}
