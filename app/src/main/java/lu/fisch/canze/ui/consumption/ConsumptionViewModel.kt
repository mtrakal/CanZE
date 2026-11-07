package lu.fisch.canze.ui.consumption

import androidx.lifecycle.viewModelScope
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.consumption.ConsumptionValues
import lu.fisch.canze.domain.consumption.ObserveConsumptionUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** The text right of "Instant Consumption". */
sealed interface InstantConsumptionText {
    /** Before the first value: the layout's "kWh/100km". */
    data object Initial : InstantConsumptionText

    /** No value (or 0 in miles mode): "-". */
    data object None : InstantConsumptionText

    /** "12 kWh/100km". */
    data class PerDistance(val value: Int, val unit: String) : InstantConsumptionText

    /** Miles mode: "3.50 mi/kWh" (100 / consumption). */
    data class DistancePerEnergy(val value: Double) : InstantConsumptionText
}

/** Everything the consumption screen draws besides its time plots. */
data class ConsumptionState(
    val car: Car,
    val milesMode: Boolean,
    /** The torque bars (as integers, NaN as 0). */
    val brakeTorque: Int = 0,
    val maxBrakeTorque: Int = 0,
    val accelTorque: Int = 0,
    /** Accelerating minus braking torque, Nm; null before the first value (the layout shows "Nm"). */
    val wheelTorque: Int? = null,
    /** The two instant consumption bars: regeneration (growing left) and consumption. */
    val consumptionNegative: Int = 0,
    val consumptionPositive: Int = 0,
    val instantConsumption: InstantConsumptionText = InstantConsumptionText.Initial,
    val values: ConsumptionValues? = null,
) {
    /** A ZOE Ph2 has no "delta with reality": its range plot is hidden. */
    val showRangePlot: Boolean get() = car != Car.ZOE_PH2
}

/** The consumption screen (was `ConsumptionActivity`): no user actions and no effects. */
class ConsumptionViewModel(observe: ObserveConsumptionUseCase, car: Car, milesMode: Boolean) : MviViewModel<ConsumptionState, Nothing, Nothing>() {

    override val state: StateFlow<ConsumptionState> = observe()
        .scan(ConsumptionState(car, milesMode)) { state, values -> reduce(state, values) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ConsumptionState(car, milesMode))

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** Unit of the torque fields and of the instant consumption field. */
        const val TORQUE_UNIT = "Nm"
        const val CONSUMPTION_UNIT = "kWh/100km"

        /** The maximum braking torque bar shows 10 above this (as `ConsumptionActivity`). */
        private const val MAX_BRAKE_LIMIT = 2047
        private const val MAX_BRAKE_FALLBACK = 10
        private const val HUNDRED = 100.0

        /** As `ConsumptionActivity.onFieldUpdateEvent`: the consumption bars keep their value while there is none. */
        fun reduce(state: ConsumptionState, values: ConsumptionValues): ConsumptionState {
            val positive = values.positiveTorque.toInt()
            val negative = values.negativeTorque.toInt()
            val potential = -values.potentialResistiveTorque.toInt()
            val consumption = values.instantConsumption
            val torques = state.copy(
                accelTorque = positive,
                brakeTorque = negative,
                wheelTorque = positive - negative,
                maxBrakeTorque = if (potential < MAX_BRAKE_LIMIT) potential else MAX_BRAKE_FALLBACK,
                values = values,
            )
            if (consumption.isNaN()) return torques.copy(instantConsumption = InstantConsumptionText.None)
            val whole = consumption.toInt()
            return torques.copy(
                consumptionNegative = -min(0, whole),
                consumptionPositive = max(0, whole),
                instantConsumption = when {
                    !state.milesMode -> InstantConsumptionText.PerDistance(whole, CONSUMPTION_UNIT)
                    consumption != 0.0 -> InstantConsumptionText.DistancePerEnergy(HUNDRED / consumption)
                    else -> InstantConsumptionText.None
                },
            )
        }
    }
}
