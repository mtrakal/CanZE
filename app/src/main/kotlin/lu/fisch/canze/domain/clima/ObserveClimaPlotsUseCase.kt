package lu.fisch.canze.domain.clima

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.ObdRepository

/** The values of the climate plots; NaN while the car has not sent one, null when it is not polled. */
data class ClimaPlotValues(
    /** Compressor power, W (not on a Spring). */
    val compressorPower: Double? = null,
    /** Compressor state (1 on, 2 off; not on a Spring). */
    val compressorState: Double? = null,
    /** Outside temperature, °C. */
    val external: Double? = null,
    /** Cabin temperature, °C. */
    val internal: Double? = null,
    /** Climate set point, °C. */
    val setpoint: Double? = null,
    /** Battery temperature, °C. */
    val battery: Double? = null,
)

/**
 * The fields the time plots of the classic climate screen poll themselves, for the modern screen:
 * the compressor power and state at the frame rate (not on a Spring), the set point every 2 s and
 * the other temperatures every 10 s.
 */
class ObserveClimaPlotsUseCase(private val obd: ObdRepository, private val car: () -> Car) {
    operator fun invoke(): Flow<ClimaPlotValues> {
        val compressor = if (car() == Car.SPRING) flowOf(emptyMap()) else obd.observe(COMPRESSOR, ObdRepository.INTERVAL_FRAME_RATE)
        return combine(
            compressor,
            obd.observe(listOf(SETPOINT), INTERVAL_SETPOINT),
            obd.observe(TEMPERATURES, INTERVAL_TEMPERATURES),
        ) { fast, setpoint, temperatures ->
            ClimaPlotValues(
                compressorPower = fast[COMPRESSOR_POWER],
                compressorState = fast[COMPRESSOR_STATE],
                external = temperatures[EXTERNAL],
                internal = temperatures[INTERNAL],
                setpoint = setpoint[SETPOINT],
                battery = temperatures[BATTERY],
            )
        }
    }

    companion object {
        const val COMPRESSOR_POWER = "764.6144.107"
        const val COMPRESSOR_STATE = "764.6143.86"
        const val EXTERNAL = "764.6143.110"
        const val INTERNAL = "764.6121.26"
        const val SETPOINT = "800.6105.24"
        const val BATTERY = "42e.44"
        const val INTERVAL_SETPOINT = 2_000
        const val INTERVAL_TEMPERATURES = 10_000
        val COMPRESSOR = listOf(COMPRESSOR_POWER, COMPRESSOR_STATE)
        val TEMPERATURES = listOf(EXTERNAL, INTERNAL, BATTERY)
    }
}
