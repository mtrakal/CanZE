package lu.fisch.canze.ui.leakcurrents

import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.leakcurrents.LeakCurrents
import lu.fisch.canze.domain.leakcurrents.ObserveLeakCurrentsUseCase
import lu.fisch.canze.ui.modern.PlotPoints
import lu.fisch.canze.ui.modern.appendPoint
import lu.fisch.canze.ui.mvi.MviViewModel

/**
 * Everything the leak currents screen draws. The classic screen has only widgets (they read their
 * fields themselves, 4.8); the modern one draws the lines of the last [LeakCurrentsViewModel.HISTORY_MS].
 */
data class LeakCurrentsState(
    val currents: LeakCurrents? = null,
    val dc: PlotPoints = emptyList(),
    val lowFrequency: PlotPoints = emptyList(),
    val highFrequency: PlotPoints = emptyList(),
    val extraHighFrequency: PlotPoints = emptyList(),
    val nowMs: Long = 0L,
)

/** The leak currents: no user actions and no effects. Collecting [state] keeps the BCB awake. */
class LeakCurrentsViewModel(observe: ObserveLeakCurrentsUseCase, clock: () -> Long = SystemClock::elapsedRealtime) :
    MviViewModel<LeakCurrentsState, Nothing, Nothing>() {

    override val state: StateFlow<LeakCurrentsState> = observe()
        .scan(LeakCurrentsState()) { state, currents -> next(state, currents, clock()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LeakCurrentsState())

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** The modern time plots show the last 10 minutes. */
        const val HISTORY_MS = 10 * 60_000L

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
