package lu.fisch.canze.domain.heatmap

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.obd.ObdRepository

/**
 * The temperatures of the 12 battery compartments, °C (NaN while the car has not sent one), polled
 * every 5 s as `HeatmapBatcompActivity` did.
 */
class ObserveCompartmentTemperaturesUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<List<Double>> = obd.observe(SIDS, INTERVAL).map { values -> SIDS.map { values[it] ?: Double.NaN } }

    companion object {
        const val COMPARTMENTS = 12
        const val INTERVAL = 5_000

        /** First compartment at bit 32, 24 bits each. */
        val SIDS: List<String> = (1..COMPARTMENTS).map { Sid.Preamble_CompartmentTemperatures + (8 + it * 24) }
    }
}
