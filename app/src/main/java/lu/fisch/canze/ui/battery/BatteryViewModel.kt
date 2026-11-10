package lu.fisch.canze.ui.battery

import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.battery.BatterySerial
import lu.fisch.canze.domain.battery.BatteryStatus
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the battery screen draws. */
data class BatteryState(
    val car: Car,
    /** The serial line under the widgets ("Serial: …", the VIN on a Spring, "" before the first value). */
    val serial: String = "",
    /** The values of the domain model; the widgets still read their fields themselves (4.8). */
    val status: BatteryStatus? = null,
    /** Real and user state of charge of the last [BatteryViewModel.HISTORY_MS], oldest first (the modern time plot). */
    val socHistory: List<SocSample> = emptyList(),
)

/** One point of the state of charge plot: [timeMs] on the ViewModel clock, real and user SOC in % (NaN: not sent). */
data class SocSample(val timeMs: Long, val real: Double, val user: Double)

sealed interface BatteryIntent {
    /** A link in the info bar was tapped. */
    data class OpenLink(val url: String) : BatteryIntent
}

sealed interface BatteryEffect {
    data class OpenUri(val url: String) : BatteryEffect
}

/**
 * The template for the screen ViewModels: [state] comes from the use case while the screen is
 * visible, intents map to new state or effects.
 */
class BatteryViewModel(observeBattery: ObserveBatteryUseCase, car: Car, clock: () -> Long = SystemClock::elapsedRealtime) :
    MviViewModel<BatteryState, BatteryIntent, BatteryEffect>() {

    override val state: StateFlow<BatteryState> = observeBattery()
        .scan(BatteryState(car)) { previous, status ->
            BatteryState(car = car, serial = serialText(status.serial), status = status, socHistory = history(previous.socHistory, status, clock()))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BatteryState(car))

    override fun onIntent(intent: BatteryIntent) {
        when (intent) {
            is BatteryIntent.OpenLink -> sendEffect(BatteryEffect.OpenUri(intent.url))
        }
    }

    companion object {
        /** The time plot shows the last 30 minutes. */
        const val HISTORY_MS = 30 * 60_000L

        /** No two points closer than this (the use case emits on every field, the SOC comes every 2 s). */
        private const val MIN_STEP_MS = 1_000L

        /**
         * [previous] plus the SOC of [status] at [now] when at least one of them is a number; within
         * [MIN_STEP_MS] of the last point that point takes the new values (keeping its time). Points older
         * than [HISTORY_MS] drop out.
         */
        fun history(previous: List<SocSample>, status: BatteryStatus, now: Long): List<SocSample> {
            val recent = previous.filter { now - it.timeMs <= HISTORY_MS }
            if (!status.realStateOfCharge.isFinite() && !status.userStateOfCharge.isFinite()) return recent
            val last = recent.lastOrNull()
            return if (last != null && now - last.timeMs < MIN_STEP_MS) {
                recent.dropLast(1) + SocSample(last.timeMs, status.realStateOfCharge, status.userStateOfCharge)
            } else {
                recent + SocSample(now, status.realStateOfCharge, status.userStateOfCharge)
            }
        }

        /** As `BatteryActivity`: hex with a "Serial:" label (and its "26" → "F" quirk), a Spring shows the text. */
        fun serialText(serial: BatterySerial?): String = when (serial) {
            null -> ""
            is BatterySerial.Number -> String.format(Locale.getDefault(), "Serial: %X", serial.value).replace(" 26", "F")
            is BatterySerial.Text -> serial.value
        }
    }
}
