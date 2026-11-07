package lu.fisch.canze.ui.auxbatt

import android.content.res.Resources
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.R
import lu.fisch.canze.domain.auxbatt.AuxBattValues
import lu.fisch.canze.domain.auxbatt.ObserveAuxBattUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.ui.mvi.MviViewModel

/** `@string/default_Dash`: a value before its first update. */
private const val NO_VALUE = "-"

/** Everything the 12 V battery screen draws besides its time plot: the texts of the table rows. */
data class AuxBattState(
    val voltage: String = NO_VALUE,
    val current: String = NO_VALUE,
    val dcDcLoad: String = NO_VALUE,
    val vehicleState: String = NO_VALUE,
    val voltageUnderLoad: String = NO_VALUE,
    val currentUnderLoad: String = NO_VALUE,
    val auxStatus: String = NO_VALUE,
    val values: AuxBattValues? = null,
)

/** The texts of the status values (`R.array.list_VehicleState*`, `list_AuxStatus`). */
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

/** The 12 V battery screen (was `AuxBattTechActivity`): no user actions and no effects. */
class AuxBattViewModel(observe: ObserveAuxBattUseCase, lists: AuxBattStatusLists) : MviViewModel<AuxBattState, Nothing, Nothing>() {

    override val state: StateFlow<AuxBattState> = observe()
        .scan(AuxBattState()) { state, values -> reduce(state, values, lists) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AuxBattState())

    override fun onIntent(intent: Nothing) = Unit

    companion object {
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
