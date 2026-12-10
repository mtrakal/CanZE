package lu.fisch.canze.ui.cansee

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import lu.fisch.canze.ui.mvi.MviViewModel

/** The WiFi mode of a CanSee dongle (the radio group). */
enum class CanSeeWifiMode(val label: String) {
    OFF("Off"),
    CLIENT("Client"),
    ACCESS_POINT("Access Point"),
}

/** Everything the CanSee settings screen draws. */
@Immutable
data class CanSeeState(
    val wifiMode: CanSeeWifiMode = CanSeeWifiMode.OFF,
    val ssid: String = "",
    val password: String = "",
    val leds: Boolean = false,
    val serialDebugging: Boolean = false,
)

sealed interface CanSeeIntent {
    data class SelectWifiMode(val mode: CanSeeWifiMode) : CanSeeIntent

    data class EditSsid(val ssid: String) : CanSeeIntent

    data class EditPassword(val password: String) : CanSeeIntent

    data class SetLeds(val on: Boolean) : CanSeeIntent

    data class SetSerialDebugging(val on: Boolean) : CanSeeIntent

    /** The back arrow: save and close. */
    data object Back : CanSeeIntent
}

sealed interface CanSeeEffect {
    data object Close : CanSeeEffect
}

/**
 * The CanSee dongle settings (was `CanSeeActivity`): a form that is not stored anywhere yet
 * (`saveOptions` was empty), so the values only live while the screen is open.
 */
class CanSeeViewModel : MviViewModel<CanSeeState, CanSeeIntent, CanSeeEffect>() {
    private val mutableState = MutableStateFlow(CanSeeState())
    override val state: StateFlow<CanSeeState> = mutableState.asStateFlow()

    override fun onIntent(intent: CanSeeIntent) {
        when (intent) {
            is CanSeeIntent.SelectWifiMode -> mutableState.update { it.copy(wifiMode = intent.mode) }
            is CanSeeIntent.EditSsid -> mutableState.update { it.copy(ssid = intent.ssid) }
            is CanSeeIntent.EditPassword -> mutableState.update { it.copy(password = intent.password) }
            is CanSeeIntent.SetLeds -> mutableState.update { it.copy(leds = intent.on) }
            is CanSeeIntent.SetSerialDebugging -> mutableState.update { it.copy(serialDebugging = intent.on) }
            CanSeeIntent.Back -> sendEffect(CanSeeEffect.Close)
        }
    }
}
