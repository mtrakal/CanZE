package lu.fisch.canze.domain.consumption

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import lu.fisch.canze.domain.obd.ObdRepository

/** The values of the three consumption plots; NaN while the car has not sent one, null when it does not have the field. */
data class ConsumptionPlotValues(
    /** Battery power, kW (negative: regeneration). */
    val power: Double? = null,
    /** State of charge, %. */
    val soc: Double? = null,
    /** km/h (mi/h in miles mode). */
    val speed: Double? = null,
    /** Instant consumption, kWh/100 km. */
    val consumption: Double? = null,
    /** Range delta with reality, km (a ZOE phase 2 does not have it). */
    val rangeDelta: Double? = null,
    /** Range estimate, km. */
    val range: Double? = null,
)

/**
 * The fields the time plots of the classic consumption screen poll themselves, for the modern
 * screen: power, speed and consumption at the frame rate, SOC and the range fields every 10 s.
 */
class ObserveConsumptionPlotsUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<ConsumptionPlotValues> = combine(
        obd.observe(FAST, ObdRepository.INTERVAL_FRAME_RATE),
        obd.observe(SLOW, INTERVAL_SLOW),
    ) { fast, slow ->
        ConsumptionPlotValues(
            power = fast[POWER],
            soc = slow[SOC],
            speed = fast[SPEED],
            consumption = fast[CONSUMPTION],
            rangeDelta = slow[RANGE_DELTA],
            range = slow[RANGE],
        )
    }

    companion object {
        const val POWER = "800.6109.24"
        const val SPEED = "5d7.0"
        const val CONSUMPTION = "800.6104.24"
        const val SOC = "42e.0"
        const val RANGE_DELTA = "800.6107.24"
        const val RANGE = "654.42"
        const val INTERVAL_SLOW = 10_000
        val FAST = listOf(POWER, SPEED, CONSUMPTION)
        val SLOW = listOf(SOC, RANGE_DELTA, RANGE)
    }
}
