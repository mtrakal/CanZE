package lu.fisch.canze.domain.battery

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.ObdRepository

/**
 * The battery values of the current car, polled while the flow is collected: the fields of
 * `activity_battery.xml` / `activity_battery_spring.xml` at the same intervals. The poller takes
 * the smallest interval asked for a field, so a use case must not ask faster than the screen did.
 *
 * Pattern for the other screens: the use case knows which fields a screen needs and turns the
 * values into a domain model; the screen never sees `Field`s.
 */
class ObserveBatteryUseCase(
    private val obd: ObdRepository,
    private val car: () -> Car,
) {
    operator fun invoke(): Flow<BatteryStatus> {
        val car = car()
        val cells = cellVoltageSids(car)
        val serial: Flow<BatterySerial> = if (car == Car.SPRING) {
            // the Spring LBC gives no serial, the Spring field definitions read the VIN instead
            obd.observeText(listOf(SERIAL), INTERVAL_SERIAL).map { BatterySerial.Text(it[SERIAL] ?: "") }
        } else {
            // as BatteryActivity: no value yet (NaN) shows as 0
            obd.observe(listOf(SERIAL), INTERVAL_SERIAL).map { BatterySerial.Number((it[SERIAL] ?: Double.NaN).toLong()) }
        }
        return combine(
            obd.observe(listOf(STATE_OF_HEALTH), INTERVAL_SLOW),
            obd.observe(listOf(REAL_SOC, USER_SOC), INTERVAL_SOC),
            obd.observe(cells, INTERVAL_SLOW),
            obd.observe(MODULE_TEMPERATURES, INTERVAL_SLOW),
            serial,
        ) { soh, soc, cellValues, temperatures, serialNumber ->
            BatteryStatus(
                stateOfHealth = soh[STATE_OF_HEALTH] ?: Double.NaN,
                realStateOfCharge = soc[REAL_SOC] ?: Double.NaN,
                userStateOfCharge = soc[USER_SOC] ?: Double.NaN,
                cellVoltages = cells.map { cellValues[it] ?: Double.NaN },
                moduleTemperatures = MODULE_TEMPERATURES.map { temperatures[it] ?: Double.NaN },
                serial = serialNumber,
            )
        }
    }

    companion object {
        const val STATE_OF_HEALTH = "658.33"
        const val REAL_SOC = "7bb.6103.192"
        const val USER_SOC = "42e.0"
        const val SERIAL = "7bb.6162.16"

        /** Polling intervals of the battery screen (ms). */
        const val INTERVAL_SLOW = 10_000
        const val INTERVAL_SOC = 2_000
        const val INTERVAL_SERIAL = 60_000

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
