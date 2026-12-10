package lu.fisch.canze.ui.summary

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.summary.ObserveSummaryUseCase
import lu.fisch.canze.domain.summary.SummaryItem
import lu.fisch.canze.domain.summary.SummaryLine
import lu.fisch.canze.ui.mvi.MviViewModel

/** One row of the summary table: what it shows and the value text. */
@Immutable
data class SummaryRow(val item: SummaryItem, val value: String = SummaryState.DASH)

/** Everything the summary screen draws. */
@Immutable
data class SummaryState(val rows: List<SummaryRow> = emptyList()) {
    companion object {
        const val DASH = "-"
    }
}

/** The summary screen has no user actions. */
sealed interface SummaryIntent

sealed interface SummaryEffect

class SummaryViewModel(observeSummary: ObserveSummaryUseCase, milesMode: Boolean) : MviViewModel<SummaryState, SummaryIntent, SummaryEffect>() {

    override val state: StateFlow<SummaryState> = observeSummary()
        .map { stateOf(it, milesMode) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), stateOf(observeSummary.lines(), milesMode))

    override fun onIntent(intent: SummaryIntent) = Unit

    companion object {
        /** Range estimate 1023 and more: not available. */
        private const val RANGE_NOT_AVAILABLE = 1023

        /** Per 100 km. */
        private const val PER_100 = 100

        /** As `SummaryActivity.onFieldUpdateEvent` / `updateTripConsumption`. */
        fun stateOf(lines: List<SummaryLine>, milesMode: Boolean): SummaryState {
            val tripDistance = lines.firstOrNull { it.item == SummaryItem.TRIP_DISTANCE }?.value ?: Double.NaN
            val tripEnergy = lines.firstOrNull { it.item == SummaryItem.TRIP_ENERGY }?.value ?: Double.NaN
            return SummaryState(
                lines.map { line ->
                    SummaryRow(
                        line.item,
                        if (line.item == SummaryItem.TRIP_CONSUMPTION) tripConsumption(tripDistance, tripEnergy, milesMode) else valueText(line),
                    )
                },
            )
        }

        fun valueText(line: SummaryLine): String {
            val value = line.value
            if (value.isNaN() || (line.sid == ObserveSummaryUseCase.RANGE_ESTIMATE && value >= RANGE_NOT_AVAILABLE)) return SummaryState.DASH
            val odometer = line.sid == ObserveSummaryUseCase.REAL_ODOMETER || line.sid == ObserveSummaryUseCase.EVC_ODOMETER
            val text = String.format(Locale.getDefault(), "%." + (if (odometer) 0 else 1) + "f", value)
            return if (line.item.withUnit) text + " " + line.unit else text
        }

        fun tripConsumption(tripDistance: Double, tripEnergy: Double, milesMode: Boolean): String = when {
            !(tripDistance > 0) || !(tripEnergy > 0) -> SummaryState.DASH

            // trip distance is already converted to miles
            milesMode -> String.format(Locale.getDefault(), "%.1f mi/kWh", tripDistance / tripEnergy)

            else -> String.format(Locale.getDefault(), "%.1f kWh/100 km", tripEnergy * PER_100 / tripDistance)
        }
    }
}
