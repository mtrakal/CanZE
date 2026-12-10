package lu.fisch.canze.domain.clima

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FieldReading
import lu.fisch.canze.domain.obd.ObdRepository

/** What the climate screen shows. A value is NaN while the car has not sent it yet. */
@Immutable
sealed interface ClimaTechValues {
    /** ZOE, Twingo, Twizy: the HVAC values; the status values are indexes into the screen's lists. */
    data class Hvac(
        val engineFanSpeed: Double,
        /** DC power out (Ph1) or thermal comfort power (Ph2), kW. */
        val climatePower: Double,
        val coolingState: Double,
        val evaporationTemperature: Double,
        val pressure: Double,
        val conditioningMode: Double,
        val loopMode: Double,
    ) : ClimaTechValues

    /** Dacia Spring (no HVAC ECU): the EVC values as their fields define them, keyed by SID. */
    data class Spring(val readings: Map<String, FieldReading>) : ClimaTechValues
}

/**
 * The fields of `ClimaTechActivity` at its intervals: on a Spring all of [SPRING_FIELDS] every 2 s,
 * otherwise the HVAC fields at the frame rate, the evaporation temperature every 10 s and the
 * pressure every second.
 */
class ObserveClimaTechUseCase(private val obd: ObdRepository, private val car: () -> Car) {
    operator fun invoke(): Flow<ClimaTechValues> {
        val car = car()
        if (car == Car.SPRING) return obd.observeReadings(SPRING_FIELDS, INTERVAL_SPRING).map { ClimaTechValues.Spring(it) }
        val power = if (car == Car.ZOE_PH2) THERMAL_COMFORT_POWER else DC_POWER_OUT
        return combine(
            obd.observe(listOf(ENGINE_FAN_SPEED, COOLING_STATE, CONDITIONING_MODE, LOOP_MODE, power), ObdRepository.INTERVAL_FRAME_RATE),
            obd.observe(listOf(EVAPORATION_TEMPERATURE), INTERVAL_EVAPORATION_TEMPERATURE),
            obd.observe(listOf(PRESSURE), INTERVAL_PRESSURE),
        ) { fast, evaporation, pressure ->
            ClimaTechValues.Hvac(
                engineFanSpeed = fast[ENGINE_FAN_SPEED] ?: Double.NaN,
                climatePower = fast[power] ?: Double.NaN,
                coolingState = fast[COOLING_STATE] ?: Double.NaN,
                evaporationTemperature = evaporation[EVAPORATION_TEMPERATURE] ?: Double.NaN,
                pressure = pressure[PRESSURE] ?: Double.NaN,
                conditioningMode = fast[CONDITIONING_MODE] ?: Double.NaN,
                loopMode = fast[LOOP_MODE] ?: Double.NaN,
            )
        }
    }

    companion object {
        const val ENGINE_FAN_SPEED = "42e.20"
        const val COOLING_STATE = "430.38"
        const val EVAPORATION_TEMPERATURE = "430.40"
        const val PRESSURE = "764.6143.134"
        const val CONDITIONING_MODE = "432.36"
        const val LOOP_MODE = "42a.48"
        const val THERMAL_COMFORT_POWER = "764.6143.88"
        const val DC_POWER_OUT = "800.6109.24"

        const val INTERVAL_EVAPORATION_TEMPERATURE = 10_000
        const val INTERVAL_PRESSURE = 1_000
        const val INTERVAL_SPRING = 2_000

        const val CLIM_BLOWER_SPEED = "7ec.6233a4.24"
        const val CLIM_AC_CONSUMPTION = "7ec.6233a7.24"
        const val CLIM_AC_COMPRESSOR_STATE = "7ec.62343b.30"
        const val CLIM_AC_COMPRESSOR_AUTH = "7ec.623435.30"
        const val CLIM_AC_COMPRESSOR_RPM = "7ec.623436.24"
        const val CLIM_AC_COMPRESSOR_VOLTAGE = "7ec.623437.24"
        const val CLIM_AC_COMPRESSOR_TEMP = "7ec.623438.24"
        const val CLIM_AC_COMPRESSOR_ERROR = "7ec.623439.30"
        const val CLIM_AC_COMPRESSOR_INTERLOCK = "7ec.623377.30"
        const val FREON_PRESSURE = "7ec.623376.24"
        const val BCB_WATER_TEMP = "7ec.623109.25"
        const val BCB_INTERNAL_TEMP = "7ec.62310a.24"
        const val HEAT_WATER_TEMP = "7ec.623307.24"
        const val CLIM_SETPOINT = "800.6105.24"
        const val FAN_CABIN_STATUS = "7ec.62332a.31"
        const val ETS_STATE = "7ec.62332b.29"
        const val FAN_ACTIVATION = "7ec.6233a8.24"
        const val ENGINE_FAN_SPEED_COUNTER = "7ec.6233f7.24"

        /** The Spring rows from top to bottom. */
        val SPRING_FIELDS = listOf(
            DC_POWER_OUT, CLIM_BLOWER_SPEED, CLIM_AC_CONSUMPTION, CLIM_AC_COMPRESSOR_STATE, CLIM_AC_COMPRESSOR_AUTH,
            CLIM_AC_COMPRESSOR_RPM, CLIM_AC_COMPRESSOR_VOLTAGE, CLIM_AC_COMPRESSOR_TEMP, CLIM_AC_COMPRESSOR_ERROR,
            CLIM_AC_COMPRESSOR_INTERLOCK, FREON_PRESSURE, BCB_WATER_TEMP, BCB_INTERNAL_TEMP, HEAT_WATER_TEMP, CLIM_SETPOINT,
            FAN_CABIN_STATUS, ETS_STATE, FAN_ACTIVATION, ENGINE_FAN_SPEED_COUNTER,
        )
    }
}
