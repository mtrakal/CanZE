package lu.fisch.canze.ui.auxbatt

import android.content.res.Resources
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.R
import lu.fisch.canze.domain.auxbatt.AuxBattValues
import lu.fisch.canze.domain.auxbatt.ObserveAuxBattUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.StoredHistory
import lu.fisch.canze.ui.modern.PlotPoints
import lu.fisch.canze.ui.modern.appendPoint
import lu.fisch.canze.ui.modern.scanFrom
import lu.fisch.canze.ui.modern.withStored
import lu.fisch.canze.ui.mvi.MviViewModel

/** `@string/default_Dash`: a value before its first update. */
private const val NO_VALUE = "-"

/** Everything the 12 V battery screen draws besides its time plot: the texts of the table rows. */
@Immutable
data class AuxBattState(
    val voltage: String = NO_VALUE,
    val current: String = NO_VALUE,
    val dcDcLoad: String = NO_VALUE,
    val vehicleState: String = NO_VALUE,
    val voltageUnderLoad: String = NO_VALUE,
    val currentUnderLoad: String = NO_VALUE,
    val auxStatus: String = NO_VALUE,
    val values: AuxBattValues? = null,
    /** Voltage and vehicle state of the last [AuxBattViewModel.HISTORY_MS] (the modern time plot). */
    val voltageHistory: PlotPoints = emptyList(),
    val stateHistory: PlotPoints = emptyList(),
    val nowMs: Long = 0L,
)

/** The texts of the status values (`R.array.list_VehicleState*`, `list_AuxStatus`). */
@Immutable
data class AuxBattStatusLists(val vehicleState: List<String>, val auxStatus: List<String>) {
    companion object {
        /** A Ph2 and a Spring use the Ph2 vehicle states. */
        fun load(resources: Resources, car: Car): AuxBattStatusLists = AuxBattStatusLists(
            vehicleState = resources
                .getStringArray(if (car == Car.ZOE_PH2 || car == Car.SPRING) R.array.list_VehicleStatePh2 else R.array.list_VehicleState)
                .toList(),
            auxStatus = resources.getStringArray(R.array.list_AuxStatus).toList(),
        )
    }
}

/**
 * The 12 V battery screen (was `AuxBattTechActivity`): no user actions and no effects. The plot
 * lines are timed on [clock] (wall time) and start with the [history] the app kept.
 */
class AuxBattViewModel(
    observe: ObserveAuxBattUseCase,
    lists: AuxBattStatusLists,
    clock: () -> Long = System::currentTimeMillis,
    history: StoredHistory? = null,
    io: CoroutineDispatcher = Dispatchers.IO,
) : MviViewModel<AuxBattState, Nothing, Nothing>() {

    override val state: StateFlow<AuxBattState> = observe()
        .scanFrom(io, { stored(history, clock()) }) { state, values -> history(reduce(state, values, lists), values, clock()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AuxBattState())

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** The modern time plot shows the last hour (the history the app keeps). */
        const val HISTORY_MS = 60 * 60_000L

        /** The lines of the [history] the app kept, up to [now]. */
        fun stored(history: StoredHistory?, now: Long): AuxBattState {
            val points = history?.of(listOf(ObserveAuxBattUseCase.VOLTAGE, ObserveAuxBattUseCase.VEHICLE_STATE)).orEmpty()
            return AuxBattState(
                voltageHistory = withStored(emptyList(), points[ObserveAuxBattUseCase.VOLTAGE].orEmpty(), now, HISTORY_MS),
                stateHistory = withStored(emptyList(), points[ObserveAuxBattUseCase.VEHICLE_STATE].orEmpty(), now, HISTORY_MS),
                nowMs = now,
            )
        }

        /** [state] with the voltage and vehicle state of [values] at [now] in its plot lines. */
        fun history(state: AuxBattState, values: AuxBattValues, now: Long): AuxBattState = state.copy(
            voltageHistory = appendPoint(state.voltageHistory, values.voltage, now, HISTORY_MS),
            stateHistory = appendPoint(state.stateHistory, values.vehicleState, now, HISTORY_MS),
            nowMs = now,
        )

        /** The activity showed states 0..7 only. */
        private const val MAX_STATUS = 7

        /** As `AuxBattTechActivity.onFieldUpdateEvent`: one decimal; a status outside 0..7 or its list keeps the last text. */
        fun reduce(state: AuxBattState, values: AuxBattValues, lists: AuxBattStatusLists): AuxBattState = state.copy(
            voltage = oneDecimal(values.voltage),
            current = oneDecimal(values.current),
            dcDcLoad = oneDecimal(values.dcDcLoad),
            vehicleState = statusText(lists.vehicleState, values.vehicleState) ?: state.vehicleState,
            voltageUnderLoad = oneDecimal(values.voltageUnderLoad),
            currentUnderLoad = oneDecimal(values.currentUnderLoad),
            auxStatus = statusText(lists.auxStatus, values.auxStatus) ?: state.auxStatus,
            values = values,
        )

        private fun oneDecimal(value: Double) = String.format(Locale.getDefault(), "%.1f", value)

        /** NaN counts as 0, as `toInt()` did. */
        private fun statusText(list: List<String>, value: Double): String? = value.toInt().takeIf { it <= MAX_STATUS }?.let { list.getOrNull(it) }
    }
}
