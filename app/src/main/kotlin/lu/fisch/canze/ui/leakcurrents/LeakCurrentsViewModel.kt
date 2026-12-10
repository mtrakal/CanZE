package lu.fisch.canze.ui.leakcurrents

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.leakcurrents.LeakCurrents
import lu.fisch.canze.domain.leakcurrents.ObserveLeakCurrentsUseCase
import lu.fisch.canze.domain.obd.StoredHistory
import lu.fisch.canze.ui.modern.PlotPoints
import lu.fisch.canze.ui.modern.appendPoint
import lu.fisch.canze.ui.modern.scanFrom
import lu.fisch.canze.ui.modern.withStored
import lu.fisch.canze.ui.mvi.MviViewModel

/**
 * Everything the leak currents screen draws. The classic screen has only widgets (they read their
 * fields themselves, 4.8); the modern one draws the lines of the last [LeakCurrentsViewModel.HISTORY_MS].
 */
@Immutable
data class LeakCurrentsState(
    val currents: LeakCurrents? = null,
    val dc: PlotPoints = emptyList(),
    val lowFrequency: PlotPoints = emptyList(),
    val highFrequency: PlotPoints = emptyList(),
    val extraHighFrequency: PlotPoints = emptyList(),
    val nowMs: Long = 0L,
)

/**
 * The leak currents: no user actions and no effects. Collecting [state] keeps the BCB awake. The
 * plot lines are timed on [clock] (wall time) and start with the [history] the app kept.
 */
class LeakCurrentsViewModel(
    observe: ObserveLeakCurrentsUseCase,
    clock: () -> Long = System::currentTimeMillis,
    history: StoredHistory? = null,
    io: CoroutineDispatcher = Dispatchers.IO,
) : MviViewModel<LeakCurrentsState, Nothing, Nothing>() {

    override val state: StateFlow<LeakCurrentsState> = observe()
        .scanFrom(io, { stored(history, clock()) }) { state, currents -> next(state, currents, clock()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LeakCurrentsState())

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** The modern time plots show the last hour (the history the app keeps). */
        const val HISTORY_MS = 60 * 60_000L

        /** The lines of the [history] the app kept, up to [now]. */
        fun stored(history: StoredHistory?, now: Long): LeakCurrentsState {
            val points = history?.of(ObserveLeakCurrentsUseCase.CURRENTS).orEmpty()
            fun line(sid: String) = withStored(emptyList(), points[sid].orEmpty(), now, HISTORY_MS)
            return LeakCurrentsState(
                dc = line(ObserveLeakCurrentsUseCase.DC),
                lowFrequency = line(ObserveLeakCurrentsUseCase.LOW_FREQUENCY),
                highFrequency = line(ObserveLeakCurrentsUseCase.HIGH_FREQUENCY),
                extraHighFrequency = line(ObserveLeakCurrentsUseCase.EXTRA_HIGH_FREQUENCY),
                nowMs = now,
            )
        }

        /** [state] with [currents] as the last values and in the plot lines at [now]. */
        fun next(state: LeakCurrentsState, currents: LeakCurrents, now: Long) = LeakCurrentsState(
            currents = currents,
            dc = appendPoint(state.dc, currents.dc, now, HISTORY_MS),
            lowFrequency = appendPoint(state.lowFrequency, currents.lowFrequency, now, HISTORY_MS),
            highFrequency = appendPoint(state.highFrequency, currents.highFrequency, now, HISTORY_MS),
            extraHighFrequency = appendPoint(state.extraHighFrequency, currents.extraHighFrequency, now, HISTORY_MS),
            nowMs = now,
        )
    }
}
