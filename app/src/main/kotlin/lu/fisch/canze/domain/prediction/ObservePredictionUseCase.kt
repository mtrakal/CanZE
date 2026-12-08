package lu.fisch.canze.domain.prediction

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import lu.fisch.canze.domain.obd.ObdRepository

/** An update of one field of the prediction screen. */
data class PredictionValue(val field: PredictionField, val value: Double)

/**
 * The fields of `PredictionActivity`, every 10 s. The prediction counts updates per field, so
 * each field comes as its own events.
 */
class ObservePredictionUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<PredictionValue> = PredictionField.entries
        .map { field -> obd.observe(listOf(field.sid), INTERVAL).mapNotNull { values -> values[field.sid]?.let { PredictionValue(field, it) } } }
        .merge()

    companion object {
        const val INTERVAL = 10_000
    }
}
