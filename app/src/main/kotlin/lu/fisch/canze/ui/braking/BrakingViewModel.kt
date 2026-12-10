package lu.fisch.canze.ui.braking

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.braking.BrakingTorques
import lu.fisch.canze.domain.braking.ObserveBrakingUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** One torque bar of the braking screen: the bar and the number on it (null: the layout's "0 Nm"). */
@Immutable
data class TorqueBar(val progress: Int = 0, val text: String? = null)

/** Everything the braking screen draws; the defaults are the layout's values before the first update. */
@Immutable
data class BrakingState(
    /** Driver torque request: friction + electrical. */
    val request: TorqueBar = TorqueBar(),
    /** The thin "aim" bar under the request: the most the motor can brake. */
    val maxBrakeProgress: Int = BrakingViewModel.MAX_BRAKE_DEFAULT,
    val electrical: TorqueBar = TorqueBar(),
    val friction: TorqueBar = TorqueBar(),
)

/** The braking screen has no user actions. */
sealed interface BrakingIntent

sealed interface BrakingEffect

class BrakingViewModel(observeBraking: ObserveBrakingUseCase) : MviViewModel<BrakingState, BrakingIntent, BrakingEffect>() {

    override val state: StateFlow<BrakingState> = observeBraking()
        .map(::stateOf)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BrakingState())

    override fun onIntent(intent: BrakingIntent) = Unit

    companion object {
        /** The bars' `android:max`. */
        const val MAX = 2048

        /** `android:progress` of the "aim" bar, also shown for an implausible potential torque. */
        const val MAX_BRAKE_DEFAULT = 20

        /** A potential torque from here on is implausible. */
        private const val MAX_BRAKE_LIMIT = 2047

        /** As `BrakingActivity.onFieldUpdateEvent`. */
        fun stateOf(torques: BrakingTorques): BrakingState {
            val request = torques.friction + torques.electrical
            val potential = -(torques.potentialResistive.toInt())
            return BrakingState(
                request = TorqueBar(request.toInt(), torqueText(request)),
                maxBrakeProgress = if (potential < MAX_BRAKE_LIMIT) potential else MAX_BRAKE_DEFAULT,
                electrical = TorqueBar(torques.electrical.toInt(), torqueText(torques.electrical)),
                friction = TorqueBar(torques.friction.toInt(), torqueText(torques.friction)),
            )
        }

        /** The number in front of the unit ("Nm" is appended by the screen). */
        fun torqueText(torque: Double): String = String.format(Locale.getDefault(), "%.0f", torque)
    }
}
