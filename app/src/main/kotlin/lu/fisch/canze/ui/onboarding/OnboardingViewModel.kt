package lu.fisch.canze.ui.onboarding

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.domain.settings.SettingsRepository
import lu.fisch.canze.ui.mvi.MviViewModel

/**
 * The first start, in this order: the terms, the car, the permissions, the connection. The car comes
 * before the permissions, so the owner of a car CanZE does not support learns it before granting anything.
 */
enum class OnboardingStep { TERMS, CAR, PERMISSIONS, CONNECTION }

@Immutable
data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.TERMS,
    /** The `CarInfo.CAR_*` value picked, null before a pick. */
    val car: Int? = null,
    /** Android allows CanZE to find and connect Bluetooth dongles (Nearby devices). */
    val bluetoothAllowed: Boolean = false,
)

sealed interface OnboardingIntent {
    data object Accept : OnboardingIntent

    data object Decline : OnboardingIntent

    data class PickCar(val car: Int) : OnboardingIntent

    /** Continue on the car and the permissions step. */
    data object Next : OnboardingIntent

    data object Back : OnboardingIntent

    /** The answer to the permission request of [OnboardingEffect.RequestBluetooth]. */
    data class PermissionsResult(val granted: Boolean) : OnboardingIntent

    /** Go on without the permissions. */
    data object Skip : OnboardingIntent

    /** The connection step is done: a dongle was saved, or the user set it for later. */
    data object Finish : OnboardingIntent
}

sealed interface OnboardingEffect {
    /** The terms were declined. */
    data object CloseApp : OnboardingEffect

    /** Ask Android for the Bluetooth permissions. */
    data object RequestBluetooth : OnboardingEffect

    /** Show the home screen. */
    data object Done : OnboardingEffect
}

/** [bluetoothAllowed] reads the permission state (it changes in Android's dialog and settings). */
class OnboardingViewModel(private val settings: SettingsRepository, private val bluetoothAllowed: () -> Boolean) :
    MviViewModel<OnboardingState, OnboardingIntent, OnboardingEffect>() {

    private val mutableState = MutableStateFlow(
        OnboardingState(
            step = if (settings.disclaimerSeen) OnboardingStep.CAR else OnboardingStep.TERMS,
            car = settings[SettingKeys.carModel],
        ),
    )
    override val state: StateFlow<OnboardingState> = mutableState.asStateFlow()

    override fun onIntent(intent: OnboardingIntent) {
        when (intent) {
            OnboardingIntent.Accept -> {
                settings.disclaimerSeen = true
                show(OnboardingStep.CAR)
            }

            OnboardingIntent.Decline -> sendEffect(OnboardingEffect.CloseApp)

            is OnboardingIntent.PickCar -> {
                // stored at once: leaving the app later must not ask for the car again
                settings.edit { this[SettingKeys.carModel] = intent.car }
                mutableState.update { it.copy(car = intent.car) }
            }

            OnboardingIntent.Next -> next()

            OnboardingIntent.Back -> previous()?.let(::show)

            is OnboardingIntent.PermissionsResult -> {
                mutableState.update { it.copy(bluetoothAllowed = intent.granted) }
                show(OnboardingStep.CONNECTION)
            }

            OnboardingIntent.Skip -> show(OnboardingStep.CONNECTION)

            OnboardingIntent.Finish -> sendEffect(OnboardingEffect.Done)
        }
    }

    private fun next() {
        val state = mutableState.value
        when (state.step) {
            OnboardingStep.CAR -> if (state.car != null) show(OnboardingStep.PERMISSIONS)

            OnboardingStep.PERMISSIONS -> if (bluetoothAllowed()) {
                show(OnboardingStep.CONNECTION)
            } else {
                sendEffect(OnboardingEffect.RequestBluetooth)
            }

            OnboardingStep.TERMS, OnboardingStep.CONNECTION -> Unit
        }
    }

    private fun previous(): OnboardingStep? = when (mutableState.value.step) {
        OnboardingStep.TERMS -> null
        OnboardingStep.CAR -> OnboardingStep.TERMS
        OnboardingStep.PERMISSIONS -> OnboardingStep.CAR
        OnboardingStep.CONNECTION -> OnboardingStep.PERMISSIONS
    }

    private fun show(step: OnboardingStep) = mutableState.update { it.copy(step = step, bluetoothAllowed = bluetoothAllowed()) }

    companion object {
        /** The first start is not done: the terms are not accepted or no car is chosen. */
        fun needed(settings: SettingsRepository): Boolean = !settings.disclaimerSeen || settings[SettingKeys.carModel] == null
    }
}
