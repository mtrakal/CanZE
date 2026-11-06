package lu.fisch.canze.ui.dash

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.dash.DashValues
import lu.fisch.canze.domain.dash.ObserveDashUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the dash draws besides its tachos (they read their fields themselves, 4.8). */
data class DashState(
    /** The braking torque bar (of [BRAKE_TORQUE_MAX]). */
    val brakeTorque: Int = 0,
    /** The accelerating torque bar (of [ACCEL_TORQUE_MAX]). */
    val accelTorque: Int = 0,
    val values: DashValues? = null,
) {
    companion object {
        const val BRAKE_TORQUE_MAX = 1536
        const val ACCEL_TORQUE_MAX = 2048
    }
}

/**
 * The dash: no user actions and no effects.
 *
 * As `DashActivity`: the bars show the torque as an integer (NaN as 0). The thin "maximum braking
 * torque" bar is never filled: the activity looked it up under a different id than the layout gave
 * it, so it stayed empty although its field is polled.
 */
class DashViewModel(observe: ObserveDashUseCase) : MviViewModel<DashState, Nothing, Nothing>() {

    override val state: StateFlow<DashState> = observe()
        .map { DashState(brakeTorque = it.negativeTorque.toInt(), accelTorque = it.positiveTorque.toInt(), values = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DashState())

    override fun onIntent(intent: Nothing) = Unit
}
