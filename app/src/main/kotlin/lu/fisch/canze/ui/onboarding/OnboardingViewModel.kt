package lu.fisch.canze.ui.onboarding

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.car.CarDetection
import lu.fisch.canze.domain.elmtest.DongleCheck
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.domain.settings.SettingsRepository
import lu.fisch.canze.ui.mvi.MviViewModel

/**
 * The first start, in this order: the terms, the permissions, the connection, the car, the dongle test.
 * The car comes after the connection, so it can be detected through the dongle just picked; the dongle
 * test (skippable) only follows when a dongle was saved.
 */
enum class OnboardingStep { TERMS, PERMISSIONS, CONNECTION, CAR, DONGLE }

/** The car detection of the car step. */
@Immutable
sealed interface Detection {
    data object Running : Detection

    /** The models the car can be; [OnboardingState.car] is set when there is only one. */
    data class Found(val cars: List<Int>) : Detection

    data object NoConnection : Detection

    data object NoAnswer : Detection
}

@Immutable
data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.TERMS,
    /** The `CarInfo.CAR_*` value picked, null before a pick. */
    val car: Int? = null,
    /** Android allows CanZE to find and connect Bluetooth dongles (Nearby devices). */
    val bluetoothAllowed: Boolean = false,
    /** A dongle was saved on the connection step: the car can be detected. */
    val dongle: Boolean = false,
    val detection: Detection? = null,
    /** The dongle test runs (about 15 s). */
    val checking: Boolean = false,
    /** The result of the last dongle test, null before one. */
    val check: DongleCheck? = null,
)

sealed interface OnboardingIntent {
    data object Accept : OnboardingIntent

    data object Decline : OnboardingIntent

    data class PickCar(val car: Int) : OnboardingIntent

    /** Continue on the permissions and the car step (finish there without a dongle); finish on the dongle step. */
    data object Next : OnboardingIntent

    data object Back : OnboardingIntent

    /** The answer to the permission request of [OnboardingEffect.RequestBluetooth]. */
    data class PermissionsResult(val granted: Boolean) : OnboardingIntent

    /** Go on without the permissions, or finish without the dongle test. */
    data object Skip : OnboardingIntent

    /** The connection step is done: [dongle] when one was saved, false when the user set it for later. */
    data class ConnectionDone(val dongle: Boolean) : OnboardingIntent

    /** Ask the car which model it is. */
    data object Detect : OnboardingIntent

    /** Test the dongle and measure its speed. */
    data object CheckDongle : OnboardingIntent
}

sealed interface OnboardingEffect {
    /** The terms were declined. */
    data object CloseApp : OnboardingEffect

    /** Ask Android for the Bluetooth permissions. */
    data object RequestBluetooth : OnboardingEffect

    /** Show the home screen. */
    data object Done : OnboardingEffect
}

/**
 * [bluetoothAllowed] reads the permission state (it changes in Android's dialog and settings);
 * [detectCar] connects the saved dongle and asks the car; [checkDongle] connects it and measures its speed.
 */
class OnboardingViewModel(
    private val settings: SettingsRepository,
    private val bluetoothAllowed: () -> Boolean,
    private val detectCar: suspend () -> CarDetection = { CarDetection.NoConnection },
    private val checkDongle: suspend () -> DongleCheck = { DongleCheck.NoConnection },
) : MviViewModel<OnboardingState, OnboardingIntent, OnboardingEffect>() {

    private val mutableState = MutableStateFlow(
        OnboardingState(
            step = if (settings.disclaimerSeen) OnboardingStep.PERMISSIONS else OnboardingStep.TERMS,
            car = settings[SettingKeys.carModel],
        ),
    )
    override val state: StateFlow<OnboardingState> = mutableState.asStateFlow()

    override fun onIntent(intent: OnboardingIntent) {
        when (intent) {
            OnboardingIntent.Accept -> {
                settings.disclaimerSeen = true
                show(OnboardingStep.PERMISSIONS)
            }

            OnboardingIntent.Decline -> sendEffect(OnboardingEffect.CloseApp)

            is OnboardingIntent.PickCar -> pick(intent.car)

            OnboardingIntent.Next -> next()

            OnboardingIntent.Back -> previous()?.let(::show)

            is OnboardingIntent.PermissionsResult -> {
                mutableState.update { it.copy(bluetoothAllowed = intent.granted) }
                show(OnboardingStep.CONNECTION)
            }

            OnboardingIntent.Skip -> skip()

            is OnboardingIntent.ConnectionDone -> {
                mutableState.update { it.copy(dongle = intent.dongle, detection = null) }
                show(OnboardingStep.CAR)
            }

            OnboardingIntent.Detect -> detect()

            OnboardingIntent.CheckDongle -> check()
        }
    }

    private fun skip() {
        when (mutableState.value.step) {
            OnboardingStep.PERMISSIONS -> show(OnboardingStep.CONNECTION)
            OnboardingStep.DONGLE -> if (!mutableState.value.checking) sendEffect(OnboardingEffect.Done)
            OnboardingStep.TERMS, OnboardingStep.CONNECTION, OnboardingStep.CAR -> Unit
        }
    }

    private fun check() {
        if (mutableState.value.checking) return
        mutableState.update { it.copy(checking = true) }
        viewModelScope.launch {
            val check = checkDongle()
            mutableState.update { it.copy(checking = false, check = check) }
        }
    }

    private fun pick(car: Int) {
        // stored at once: leaving the app later must not ask for the car again
        settings.edit { this[SettingKeys.carModel] = car }
        mutableState.update { it.copy(car = car) }
    }

    private fun detect() {
        if (mutableState.value.detection == Detection.Running) return
        mutableState.update { it.copy(detection = Detection.Running) }
        viewModelScope.launch {
            val detection = when (val found = detectCar()) {
                is CarDetection.Found -> Detection.Found(found.cars)
                CarDetection.NoConnection -> Detection.NoConnection
                CarDetection.NoAnswer -> Detection.NoAnswer
            }
            mutableState.update { it.copy(detection = detection) }
            (detection as? Detection.Found)?.cars?.singleOrNull()?.let(::pick)
        }
    }

    private fun next() {
        val state = mutableState.value
        when (state.step) {
            OnboardingStep.PERMISSIONS -> if (bluetoothAllowed()) {
                show(OnboardingStep.CONNECTION)
            } else {
                sendEffect(OnboardingEffect.RequestBluetooth)
            }

            OnboardingStep.CAR -> when {
                state.car == null -> Unit
                state.dongle -> show(OnboardingStep.DONGLE)
                else -> sendEffect(OnboardingEffect.Done)
            }

            OnboardingStep.DONGLE -> if (!state.checking) sendEffect(OnboardingEffect.Done)

            OnboardingStep.TERMS, OnboardingStep.CONNECTION -> Unit
        }
    }

    private fun previous(): OnboardingStep? = when (mutableState.value.step) {
        OnboardingStep.TERMS -> null
        OnboardingStep.PERMISSIONS -> OnboardingStep.TERMS
        OnboardingStep.CONNECTION -> OnboardingStep.PERMISSIONS
        OnboardingStep.CAR -> OnboardingStep.CONNECTION
        OnboardingStep.DONGLE -> OnboardingStep.CAR.takeUnless { mutableState.value.checking }
    }

    private fun show(step: OnboardingStep) = mutableState.update { it.copy(step = step, bluetoothAllowed = bluetoothAllowed()) }

    companion object {
        /** The first start is not done: the terms are not accepted or no car is chosen. */
        fun needed(settings: SettingsRepository): Boolean = !settings.disclaimerSeen || settings[SettingKeys.carModel] == null
    }
}
