package lu.fisch.canze.domain.range

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import lu.fisch.canze.domain.obd.ObdRepository

/** What the range screen computes with. A value is NaN while the car has not sent it yet. */
@Immutable
data class RangeValues(
    /** Range the car estimates, km. */
    val rangeEstimate: Double,
    /** Energy available in the battery, kWh. */
    val availableEnergy: Double,
    /** Average, worst and best average consumption, kWh/100 km. */
    val averageConsumption: Double,
    val worstAverageConsumption: Double,
    val bestAverageConsumption: Double,
)

/**
 * The fields of `RangeActivity` at its intervals: range, energy and average consumption every
 * 2 s, the worst and best averages every 8 s. (Its time plot asks range and energy every 10 s;
 * the poller takes the faster one.)
 */
class ObserveRangeUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<RangeValues> = combine(
        obd.observe(FAST_FIELDS, INTERVAL_FAST),
        obd.observe(SLOW_FIELDS, INTERVAL_SLOW),
    ) { fast, slow ->
        RangeValues(
            rangeEstimate = fast[RANGE_ESTIMATE] ?: Double.NaN,
            availableEnergy = fast[AVAILABLE_ENERGY] ?: Double.NaN,
            averageConsumption = fast[AVERAGE_CONSUMPTION] ?: Double.NaN,
            worstAverageConsumption = slow[WORST_AVERAGE_CONSUMPTION] ?: Double.NaN,
            bestAverageConsumption = slow[BEST_AVERAGE_CONSUMPTION] ?: Double.NaN,
        )
    }

    companion object {
        const val RANGE_ESTIMATE = "654.42"
        const val AVAILABLE_ENERGY = "427.49"
        const val AVERAGE_CONSUMPTION = "654.52"
        const val WORST_AVERAGE_CONSUMPTION = "62d.0"
        const val BEST_AVERAGE_CONSUMPTION = "62d.10"

        val FAST_FIELDS = listOf(RANGE_ESTIMATE, AVAILABLE_ENERGY, AVERAGE_CONSUMPTION)
        val SLOW_FIELDS = listOf(WORST_AVERAGE_CONSUMPTION, BEST_AVERAGE_CONSUMPTION)

        const val INTERVAL_FAST = 2_000
        const val INTERVAL_SLOW = 8_000

        /** `custom:intervals` of the time plot (range and energy). */
        const val INTERVAL_PLOT = 10_000
    }
}

/** The driving style loss of the range screen, stored as a whole percentage. */
interface RangeLossStore {
    /** The stored loss, % (10 when none was stored). */
    fun load(): Int

    fun save(percent: Int)
}
