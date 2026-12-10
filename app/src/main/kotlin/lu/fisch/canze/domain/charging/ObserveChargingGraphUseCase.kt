package lu.fisch.canze.domain.charging

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import lu.fisch.canze.domain.obd.ObdRepository

/** What the charging graphs show. A value is NaN while the car has not sent it yet. */
@Immutable
data class ChargingGraphValues(
    /** Current the charging station allows (pilot), A. */
    val pilotCurrent: Double,
    /** Charging power, kW. */
    val chargingPower: Double,
    /** Power the battery accepts at most, kW. */
    val maxChargingPower: Double,
    /** Charging power on the DC side, kW. */
    val dcChargingPower: Double,
    /** Energy available in the battery, kWh. */
    val availableEnergy: Double,
    /** Battery temperature, °C. */
    val batteryTemperature: Double,
)

/**
 * The values of the charging graphs (`activity_charging_graph.xml`), polled at the intervals of
 * its widgets: 10 s, the battery temperature (no interval in the layout) at the frame rate.
 */
class ObserveChargingGraphUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<ChargingGraphValues> = combine(
        obd.observe(SLOW_FIELDS, INTERVAL),
        obd.observe(listOf(BATTERY_TEMPERATURE), ObdRepository.INTERVAL_FRAME_RATE),
    ) { slow, temperature ->
        ChargingGraphValues(
            pilotCurrent = slow[PILOT_CURRENT] ?: Double.NaN,
            chargingPower = slow[CHARGING_POWER] ?: Double.NaN,
            maxChargingPower = slow[MAX_CHARGING_POWER] ?: Double.NaN,
            dcChargingPower = slow[DC_CHARGING_POWER] ?: Double.NaN,
            availableEnergy = slow[AVAILABLE_ENERGY] ?: Double.NaN,
            batteryTemperature = temperature[BATTERY_TEMPERATURE] ?: Double.NaN,
        )
    }

    companion object {
        const val PILOT_CURRENT = "800.610d.24"
        const val CHARGING_POWER = "427.40"
        const val MAX_CHARGING_POWER = "7bb.6101.336"
        const val DC_CHARGING_POWER = "800.6103.24"
        const val AVAILABLE_ENERGY = "427.49"
        const val BATTERY_TEMPERATURE = "42e.44"

        /** `custom:intervals` of the graphs (ms). */
        const val INTERVAL = 10_000

        /** The fields the layout polls every [INTERVAL]. */
        val SLOW_FIELDS = listOf(PILOT_CURRENT, CHARGING_POWER, MAX_CHARGING_POWER, DC_CHARGING_POWER, AVAILABLE_ENERGY)
    }
}
