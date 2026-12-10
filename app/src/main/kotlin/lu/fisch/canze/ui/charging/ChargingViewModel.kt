package lu.fisch.canze.ui.charging

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.charging.ChargingStatus
import lu.fisch.canze.domain.charging.ObserveChargingUseCase
import lu.fisch.canze.domain.obd.StoredHistory
import lu.fisch.canze.ui.modern.appendPoint
import lu.fisch.canze.ui.modern.scanFrom
import lu.fisch.canze.ui.modern.withStored
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the charging screen draws; "-" until a value came. */
@Immutable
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
    /** The last DC power as a number (kW, NaN before a value): the hero card and the charging chip. */
    val dcPowerKw: Double = Double.NaN,
    /** The last usable state of charge as a number (%, NaN before a value): the ring of the hero card. */
    val userSocPercent: Double = Double.NaN,
    /** DC power of the last [ChargingViewModel.HISTORY_MS], oldest first (the modern time plot). */
    val powerHistory: List<PowerSample> = emptyList(),
) {
    /** The battery takes power: more than [CHARGING_KW]. */
    val charging: Boolean get() = dcPowerKw.isFinite() && dcPowerKw > CHARGING_KW

    companion object {
        const val CHARGING_KW = 0.5
    }
}

/** One point of the charging power plot: [timeMs] on the ViewModel clock, DC power in kW. */
@Immutable
data class PowerSample(val timeMs: Long, val kw: Double)

/**
 * The charging screen has no user actions; [clock] (wall time) times the points of the power plot,
 * which starts with the [history] the app kept.
 */
class ChargingViewModel(
    observe: ObserveChargingUseCase,
    clock: () -> Long = System::currentTimeMillis,
    history: StoredHistory? = null,
    io: CoroutineDispatcher = Dispatchers.IO,
) : MviViewModel<ChargingState, Nothing, Nothing>() {

    override val state: StateFlow<ChargingState> = observe()
        .scanFrom(io, { stored(history, clock()) }) { previous, status ->
            next(previous, status).copy(powerHistory = history(previous.powerHistory, status.dcPower, clock()))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ChargingState())

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** The time plot shows the last hour (the history the app keeps). */
        const val HISTORY_MS = 60 * 60_000L

        /** The power line of the [history] the app kept, up to [now]. */
        fun stored(history: StoredHistory?, now: Long): ChargingState {
            val points = history?.points(Sid.DcPowerIn).orEmpty()
            return ChargingState(powerHistory = withStored(emptyList(), points, now, HISTORY_MS).map { (time, kw) -> PowerSample(time, kw) })
        }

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
                dcPowerKw = status.dcPower ?: previous.dcPowerKw,
                userSocPercent = status.userSoc ?: previous.userSocPercent,
            )
        }

        /** [previous] plus [dcPower] at [now] (see [appendPoint]). */
        fun history(previous: List<PowerSample>, dcPower: Double?, now: Long): List<PowerSample> =
            appendPoint(previous.map { it.timeMs to it.kw }, dcPower, now, HISTORY_MS).map { (time, kw) -> PowerSample(time, kw) }

        private fun decimal(value: Double): String = String.format(Locale.getDefault(), "%.1f", value)

        private fun decimal(previous: String, value: Double?): String = value?.let { decimal(it) } ?: previous
    }
}
