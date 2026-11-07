package lu.fisch.canze.ui.charging

import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.charging.ChargingStatus
import lu.fisch.canze.domain.charging.ObserveChargingUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the charging screen draws; "-" until a value came. */
data class ChargingState(
    val availableChargingPower: String = DASH,
    val maxCharge: String = DASH,
    /** The battery takes clearly less than the charger offers: the max charge box gets the alarm colour. */
    val maxChargeAlarm: Boolean = false,
    val dcPower: String = DASH,
    val range: String = DASH,
    val userSoc: String = DASH,
    val realSoc: String = DASH,
    val stateOfHealth: String = DASH,
    val hvTemperature: String = DASH,
)

/** The charging screen has no user actions. */
class ChargingViewModel(observe: ObserveChargingUseCase) : MviViewModel<ChargingState, Nothing, Nothing>() {

    override val state: StateFlow<ChargingState> = observe()
        .scan(ChargingState()) { previous, status -> next(previous, status) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ChargingState())

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** Above this the available charging power is not real (no charger). */
        private const val MAX_CHARGING_POWER_KW = 45.0

        /** The battery takes less than this share of the offered power: alarm. */
        private const val ALARM_SHARE = 0.8

        /** A range estimate of 1023 km or more means "no estimate". */
        private const val NO_RANGE_KM = 1023

        /**
         * As `ChargingActivity.onFieldUpdateEvent`: one decimal (NaN shows "NaN"), "---" for no
         * charger or no range estimate; a field the car does not have (null) keeps its text.
         */
        fun next(previous: ChargingState, status: ChargingStatus): ChargingState {
            // the power last offered (0 before the first value)
            val offered = status.availableChargingPower ?: 0.0
            return previous.copy(
                availableChargingPower = status.availableChargingPower
                    ?.let { if (it > MAX_CHARGING_POWER_KW) "---" else decimal(it) }
                    ?: previous.availableChargingPower,
                maxCharge = decimal(previous.maxCharge, status.maxCharge),
                maxChargeAlarm = status.maxCharge
                    ?.let { it < offered * ALARM_SHARE && offered < MAX_CHARGING_POWER_KW }
                    ?: previous.maxChargeAlarm,
                dcPower = decimal(previous.dcPower, status.dcPower),
                range = status.rangeEstimate
                    ?.let { if (it >= NO_RANGE_KM) "---" else String.format(Locale.getDefault(), "%.0f", it) }
                    ?: previous.range,
                userSoc = decimal(previous.userSoc, status.userSoc),
                realSoc = decimal(previous.realSoc, status.realSoc),
                stateOfHealth = decimal(previous.stateOfHealth, status.stateOfHealth),
                hvTemperature = decimal(previous.hvTemperature, status.hvTemperature),
            )
        }

        private fun decimal(value: Double): String = String.format(Locale.getDefault(), "%.1f", value)

        private fun decimal(previous: String, value: Double?): String = value?.let { decimal(it) } ?: previous
    }
}
