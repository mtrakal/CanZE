package lu.fisch.canze.ui.charginggraph

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.charging.ChargingGraphValues
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the charging graphs screen draws: only widgets, they read their fields themselves (4.8). */
data class ChargingGraphState(val values: ChargingGraphValues? = null)

/** The charging graphs: no user actions and no effects. */
class ChargingGraphViewModel(observe: ObserveChargingGraphUseCase) : MviViewModel<ChargingGraphState, Nothing, Nothing>() {

    override val state: StateFlow<ChargingGraphState> = observe()
        .map { ChargingGraphState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ChargingGraphState())

    override fun onIntent(intent: Nothing) = Unit
}
