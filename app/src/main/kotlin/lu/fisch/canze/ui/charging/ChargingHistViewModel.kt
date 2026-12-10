package lu.fisch.canze.ui.charging

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.charging.ChargingHistory
import lu.fisch.canze.domain.charging.ObserveChargingHistoryUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** One row of the history table: odometer, end status, type, end SOC, end temperature, duration. */
@Immutable
data class ChargingSessionTexts(
    val odometer: String = DASH,
    val endStatus: String = DASH,
    val type: String = DASH,
    val endSoc: String = DASH,
    val endTemperature: String = DASH,
    val duration: String = DASH,
)

/** Everything the charging history screen draws; "-" until a value came. */
@Immutable
data class ChargingHistState(
    val sessions: List<ChargingSessionTexts> = List(ChargingHistory.SESSIONS) { ChargingSessionTexts() },
    val totalKwh: String = DASH,
    val regenKwh: String = DASH,
    val fullCharges: String = DASH,
    val partialCharges: String = DASH,
)

/**
 * The charging history screen has no user actions. [endStatuses] and [types] are
 * `list_ChargingHistEnd` / `list_ChargingHistTyp`.
 */
class ChargingHistViewModel(observe: ObserveChargingHistoryUseCase, endStatuses: List<String>, types: List<String>) :
    MviViewModel<ChargingHistState, Nothing, Nothing>() {

    override val state: StateFlow<ChargingHistState> = observe()
        .scan(ChargingHistState()) { previous, history -> next(previous, history, endStatuses, types) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ChargingHistState())

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /**
         * As `ChargingHistActivity.onFieldUpdateEvent`: numbers without decimals ("" without a value),
         * end status and type from their lists ("---" without a value or outside the list); a field
         * the car does not have (null) keeps its text.
         */
        fun next(previous: ChargingHistState, history: ChargingHistory, endStatuses: List<String>, types: List<String>) =
            ChargingHistState(
                sessions = previous.sessions.mapIndexed { i, p ->
                    val s = history.sessions[i]
                    ChargingSessionTexts(
                        odometer = whole(p.odometer, s.odometer),
                        endStatus = pick(p.endStatus, s.endStatus, endStatuses),
                        type = pick(p.type, s.type, types),
                        endSoc = whole(p.endSoc, s.endSoc),
                        endTemperature = whole(p.endTemperature, s.endTemperature),
                        duration = whole(p.duration, s.duration),
                    )
                },
                totalKwh = whole(previous.totalKwh, history.totalKwh),
                regenKwh = whole(previous.regenKwh, history.regenKwh),
                fullCharges = whole(previous.fullCharges, history.fullCharges),
                partialCharges = whole(previous.partialCharges, history.partialCharges),
            )

        private fun whole(previous: String, value: Double?): String = when {
            value == null -> previous
            value.isNaN() -> ""
            else -> String.format(Locale.getDefault(), "%.0f", value)
        }

        private fun pick(previous: String, value: Double?, list: List<String>): String = when {
            value == null -> previous
            value.isNaN() -> "---"
            else -> list.getOrNull(value.toInt()) ?: "---"
        }
    }
}
