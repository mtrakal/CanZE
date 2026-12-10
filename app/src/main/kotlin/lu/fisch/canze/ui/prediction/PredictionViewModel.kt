package lu.fisch.canze.ui.prediction

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.prediction.ChargingPredictor
import lu.fisch.canze.domain.prediction.ObservePredictionUseCase
import lu.fisch.canze.domain.prediction.Prediction
import lu.fisch.canze.ui.mvi.MviViewModel

/** A line of the prediction table: duration (hh:mm), state of charge, range, DC power. */
@Immutable
data class PredictionTableRow(
    val time: String = PredictionState.DASH,
    val stateOfCharge: String = PredictionState.DASH,
    val range: String = PredictionState.DASH,
    val dcPower: String = PredictionState.DASH,
)

/** Everything the prediction screen draws; the defaults are the layout's dashes. */
@Immutable
data class PredictionState(
    val rows: List<PredictionTableRow> = List(ROWS) { PredictionTableRow() },
    val batteryTemperature: String = DASH,
    val acPower: String = DASH,
    val stateOfCharge: String = DASH,
) {
    companion object {
        const val DASH = "-"

        /** Every 10th of the 100 ticks. */
        const val ROWS = 10
    }
}

/** The prediction screen has no user actions. */
sealed interface PredictionIntent

sealed interface PredictionEffect

/** `PredictionActivity`: [predictor] holds the battery model of the car. */
class PredictionViewModel(observePrediction: ObservePredictionUseCase, predictor: ChargingPredictor) :
    MviViewModel<PredictionState, PredictionIntent, PredictionEffect>() {

    private val local = MutableStateFlow(PredictionState())

    override val state: StateFlow<PredictionState> = channelFlow {
        launch {
            observePrediction().collect { update ->
                predictor.onValue(update.field, update.value)?.let { prediction -> local.update { stateOf(it, prediction) } }
            }
        }
        local.collect { send(it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), local.value)

    override fun onIntent(intent: PredictionIntent) = Unit

    companion object {
        /** Shown in the AC power line when the car does not charge (not translated in the old screen). */
        const val NOT_CHARGING = "Not charging"

        /** The table time when not charging. */
        const val NO_TIME = "00:00"

        private const val SECONDS_PER_MINUTE = 60
        private const val MINUTES_PER_HOUR = 60

        /** As `PredictionActivity.runPrediction`: a range is only replaced when it could be computed. */
        fun stateOf(previous: PredictionState, prediction: Prediction): PredictionState {
            val power = prediction.chargerPower
            val rows = if (power == null) {
                List(PredictionState.ROWS) { PredictionTableRow(time = NO_TIME) }
            } else {
                previous.rows.mapIndexed { index, old ->
                    val row = prediction.rows[index]
                    PredictionTableRow(
                        time = formatTime(row.seconds),
                        stateOfCharge = row.stateOfCharge.toString(),
                        range = row.range?.toString() ?: old.range,
                        dcPower = String.format(Locale.getDefault(), "%.1f", row.dcPower),
                    )
                }
            }
            return PredictionState(
                rows = rows,
                batteryTemperature = "${prediction.batteryTemperature}°C",
                acPower = if (power == null) NOT_CHARGING else "$power kW",
                stateOfCharge = "${prediction.stateOfCharge}%",
            )
        }

        /** Seconds as hh:mm. */
        fun formatTime(seconds: Int): String {
            val minutes = seconds / SECONDS_PER_MINUTE
            return "%02d:%02d".format(Locale.ROOT, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
        }
    }
}
