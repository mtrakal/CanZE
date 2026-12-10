package lu.fisch.canze.ui.charginggraph

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.charging.ChargingGraphValues
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase
import lu.fisch.canze.domain.obd.StoredHistory
import lu.fisch.canze.ui.modern.PlotPoints
import lu.fisch.canze.ui.modern.appendPoint
import lu.fisch.canze.ui.modern.scanFrom
import lu.fisch.canze.ui.modern.withStored
import lu.fisch.canze.ui.mvi.MviViewModel

/**
 * Everything the charging graphs screen draws: the classic widgets read their fields themselves
 * (4.8), the modern plots draw [plots].
 */
@Immutable
data class ChargingGraphState(val values: ChargingGraphValues? = null, val plots: ChargingGraphPlots = ChargingGraphPlots())

/** The lines of the modern plots of the last [ChargingGraphViewModel.HISTORY_MS], [nowMs] the newest time. */
@Immutable
data class ChargingGraphPlots(
    val pilotCurrent: PlotPoints = emptyList(),
    val chargingPower: PlotPoints = emptyList(),
    val maxChargingPower: PlotPoints = emptyList(),
    val dcChargingPower: PlotPoints = emptyList(),
    val availableEnergy: PlotPoints = emptyList(),
    val batteryTemperature: PlotPoints = emptyList(),
    val nowMs: Long = 0L,
) {
    /** These lines plus [values] at [now]. */
    fun next(values: ChargingGraphValues, now: Long): ChargingGraphPlots {
        val window = ChargingGraphViewModel.HISTORY_MS
        return ChargingGraphPlots(
            pilotCurrent = appendPoint(pilotCurrent, values.pilotCurrent, now, window),
            chargingPower = appendPoint(chargingPower, values.chargingPower, now, window),
            maxChargingPower = appendPoint(maxChargingPower, values.maxChargingPower, now, window),
            dcChargingPower = appendPoint(dcChargingPower, values.dcChargingPower, now, window),
            availableEnergy = appendPoint(availableEnergy, values.availableEnergy, now, window),
            batteryTemperature = appendPoint(batteryTemperature, values.batteryTemperature, now, window),
            nowMs = now,
        )
    }

    companion object {
        /** The lines of the [history] the app kept, up to [now]. */
        fun stored(history: StoredHistory?, now: Long): ChargingGraphPlots {
            val points = history?.of(ObserveChargingGraphUseCase.SLOW_FIELDS + ObserveChargingGraphUseCase.BATTERY_TEMPERATURE).orEmpty()
            fun line(sid: String) = withStored(emptyList(), points[sid].orEmpty(), now, ChargingGraphViewModel.HISTORY_MS)
            return ChargingGraphPlots(
                pilotCurrent = line(ObserveChargingGraphUseCase.PILOT_CURRENT),
                chargingPower = line(ObserveChargingGraphUseCase.CHARGING_POWER),
                maxChargingPower = line(ObserveChargingGraphUseCase.MAX_CHARGING_POWER),
                dcChargingPower = line(ObserveChargingGraphUseCase.DC_CHARGING_POWER),
                availableEnergy = line(ObserveChargingGraphUseCase.AVAILABLE_ENERGY),
                batteryTemperature = line(ObserveChargingGraphUseCase.BATTERY_TEMPERATURE),
                nowMs = now,
            )
        }
    }
}

/**
 * The charging graphs: no user actions and no effects; the plot lines are kept on [clock] (wall
 * time) and start with the [history] the app kept.
 */
class ChargingGraphViewModel(
    observe: ObserveChargingGraphUseCase,
    clock: () -> Long = System::currentTimeMillis,
    history: StoredHistory? = null,
    io: CoroutineDispatcher = Dispatchers.IO,
) : MviViewModel<ChargingGraphState, Nothing, Nothing>() {

    override val state: StateFlow<ChargingGraphState> = observe()
        .scanFrom(io, { ChargingGraphState(plots = ChargingGraphPlots.stored(history, clock())) }) { state, values ->
            ChargingGraphState(values, state.plots.next(values, clock()))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ChargingGraphState())

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** The modern plots show the last two hours, a charging session. */
        const val HISTORY_MS = 2 * 60 * 60_000L
    }
}
