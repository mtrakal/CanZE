package lu.fisch.canze.domain.battery

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.ObdRepository

/**
 * The battery values of the current car, polled while the flow is collected (the fields of
 * `activity_battery.xml` / `activity_battery_spring.xml`).
 *
 * Pattern for the other screens: the use case knows which fields a screen needs and turns the
 * values into a domain model; the screen never sees `Field`s or SIDs.
 */
class ObserveBatteryUseCase(
    private val obd: ObdRepository,
    private val car: () -> Car,
) {
    operator fun invoke(): Flow<BatteryStatus> {
        val cells = cellVoltageSids(car())
        val sids = listOf(STATE_OF_HEALTH, REAL_SOC, USER_SOC) + cells + MODULE_TEMPERATURES
        return obd.observe(sids).map { values ->
            fun value(sid: String) = values[sid] ?: Double.NaN
            BatteryStatus(
                stateOfHealth = value(STATE_OF_HEALTH),
                realStateOfCharge = value(REAL_SOC),
                userStateOfCharge = value(USER_SOC),
                cellVoltages = cells.map(::value),
                moduleTemperatures = MODULE_TEMPERATURES.map(::value),
            )
        }
    }

    companion object {
        const val STATE_OF_HEALTH = "658.33"
        const val REAL_SOC = "7bb.6103.192"
        const val USER_SOC = "42e.0"

        /** 12 modules, 24 bits apart. */
        val MODULE_TEMPERATURES: List<String> = (0 until 12).map { "7bb.6104.${32 + 24 * it}" }

        /** 62 cells in frame 6141, the rest in 6142 (16 bits each): 96 on a ZOE, 72 on a Spring. */
        fun cellVoltageSids(car: Car): List<String> {
            val cellCount = if (car == Car.SPRING) 72 else 96
            return (0 until cellCount).map { cell ->
                if (cell < 62) "7bb.6141.${16 * (cell + 1)}" else "7bb.6142.${16 * (cell - 61)}"
            }
        }
    }
}
