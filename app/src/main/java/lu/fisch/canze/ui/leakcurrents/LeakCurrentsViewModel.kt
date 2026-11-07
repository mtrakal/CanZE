package lu.fisch.canze.ui.leakcurrents

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.leakcurrents.LeakCurrents
import lu.fisch.canze.domain.leakcurrents.ObserveLeakCurrentsUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the leak currents screen draws: only widgets, they read their fields themselves (4.8). */
data class LeakCurrentsState(val currents: LeakCurrents? = null)

/** The leak currents: no user actions and no effects. Collecting [state] keeps the BCB awake. */
class LeakCurrentsViewModel(observe: ObserveLeakCurrentsUseCase) : MviViewModel<LeakCurrentsState, Nothing, Nothing>() {

    override val state: StateFlow<LeakCurrentsState> = observe()
        .map { LeakCurrentsState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LeakCurrentsState())

    override fun onIntent(intent: Nothing) = Unit
}
