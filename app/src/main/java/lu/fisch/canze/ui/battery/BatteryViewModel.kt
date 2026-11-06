package lu.fisch.canze.ui.battery

import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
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
)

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
class BatteryViewModel(observeBattery: ObserveBatteryUseCase, car: Car) :
    MviViewModel<BatteryState, BatteryIntent, BatteryEffect>() {

    override val state: StateFlow<BatteryState> = observeBattery()
        .map { BatteryState(car = car, serial = serialText(it.serial), status = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BatteryState(car))

    override fun onIntent(intent: BatteryIntent) {
        when (intent) {
            is BatteryIntent.OpenLink -> sendEffect(BatteryEffect.OpenUri(intent.url))
        }
    }

    companion object {
        /** As `BatteryActivity`: hex with a "Serial:" label (and its "26" → "F" quirk), a Spring shows the text. */
        fun serialText(serial: BatterySerial?): String = when (serial) {
            null -> ""
            is BatterySerial.Number -> String.format(Locale.getDefault(), "Serial: %X", serial.value).replace(" 26", "F")
            is BatterySerial.Text -> serial.value
        }
    }
}
