package lu.fisch.canze.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.home.HomeStatus
import lu.fisch.canze.domain.home.ObserveHomeStatusUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** The texts of the status card of the modern home screen; "-" without a value. */
@Immutable
data class HomeStatusState(
    val userSoc: String = DASH,
    /** The progress bar under the state of charge, 0 to 1. */
    val socFraction: Float = 0f,
    val range: String = DASH,
    val stateOfHealth: String = DASH,
    val auxVoltage: String = DASH,
    /** The plug: null while not known. */
    val plugged: Boolean? = null,
) {
    companion object {
        const val DASH = "-"
    }
}

/** The status card of the modern home screen: no user actions and no effects. */
class HomeStatusViewModel(observe: ObserveHomeStatusUseCase) : MviViewModel<HomeStatusState, Nothing, Nothing>() {

    override val state: StateFlow<HomeStatusState> = observe()
        .map(::stateOf)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeStatusState())

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        private const val PERCENT = 100f

        /** Whole numbers for SOC, range and SOH, one decimal for the 12 V. */
        fun stateOf(status: HomeStatus): HomeStatusState = HomeStatusState(
            userSoc = format("%.0f", status.userSoc),
            socFraction = status.userSoc.takeIf { it.isFinite() }?.let { (it.toFloat() / PERCENT).coerceIn(0f, 1f) } ?: 0f,
            range = format("%.0f", status.range),
            stateOfHealth = format("%.0f", status.stateOfHealth),
            auxVoltage = format("%.1f", status.auxVoltage),
            plugged = status.plugged,
        )

        private fun format(pattern: String, value: Double): String =
            value.takeIf { it.isFinite() }?.let { String.format(Locale.getDefault(), pattern, it) } ?: HomeStatusState.DASH
    }
}
