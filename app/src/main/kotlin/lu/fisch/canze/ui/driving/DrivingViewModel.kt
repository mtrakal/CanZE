package lu.fisch.canze.ui.driving

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import lu.fisch.canze.domain.driving.DrivingValues
import lu.fisch.canze.domain.driving.ObserveDrivingUseCase
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.domain.driving.eco.EcoTracker
import lu.fisch.canze.domain.settings.SettingsRepository
import lu.fisch.canze.ui.mvi.MviViewModel

/**
 * The eco colour of the driving screens: [state] and [smoothedKw] from the [EcoTracker] (the disc),
 * [instantKw] the latest valid power (the ring); null when the car gave no usable value.
 * [dynamics] is the smoothed power on the colour scale of the header background
 * ([lu.fisch.canze.domain.driving.eco.EcoThresholds.dynamicsOf], 0 blue (regeneration), 1 green .. 4 purple); null when NEUTRAL.
 */
@Immutable
data class DrivingEco(val state: EcoState = EcoState.NEUTRAL, val smoothedKw: Double? = null, val instantKw: Double? = null, val dynamics: Float? = null)

/** The trip lines of the driving screen. */
@Immutable
sealed interface TripDisplay {
    /** No trip meter value yet: the layout's "0", "-", "-". */
    data object NotYet : TripDisplay

    /** The trip meter was reset since the start was saved: "Reset", "", "". */
    data object Reset : TripDisplay

    /** No distance or energy yet: "..." three times. */
    data object Waiting : TripDisplay

    data class Values(val consumption: String, val distance: String, val energy: String) : TripDisplay
}

/** Everything the driving screen draws; the defaults are the layout before the first update. */
@Immutable
data class DrivingState(
    val milesMode: Boolean = false,
    /** Pedal position, of [PEDAL_MAX]. */
    val pedalProgress: Int = PEDAL_DEFAULT,
    /** Total negative torque (decelerating), of [BRAKE_MAX]. */
    val brakeTorqueProgress: Int = 0,
    /** The thin "aim" bar: the most the motor can brake, of [BRAKE_MAX]. */
    val maxBrakeProgress: Int = MAX_BRAKE_DEFAULT,
    /** Total positive torque (accelerating), of [ACCEL_MAX]. */
    val accelTorqueProgress: Int = 0,
    val speed: String = DASH,
    /** The car's speed unrounded (the unit of the settings); null before the first value. The modern gauge shows it whole. */
    val speedValue: Double? = null,
    val consumption: String = DASH,
    val distanceToDestination: String = DASH,
    val distanceAvailableAtDestination: String = DASH,
    val trip: TripDisplay = TripDisplay.NotYet,
    val stateOfCharge: String = DASH,
    /** The usable state of charge as a number, for the HUD bar; null before the first value. */
    val stateOfChargeValue: Double? = null,
    /** The range estimate, whole, in the unit of the distances; "-" when the car gave none. The HUD mirror shows it. */
    val rangeEstimate: String = DASH,
    /** The ECO button of the car is on (power and heating limited): the ECO badge under the speed. */
    val ecoMode: Boolean = false,
    /** The "remaining distance" dialog is open. */
    val distanceDialog: Boolean = false,
) {
    companion object {
        const val DASH = "-"
        const val PEDAL_MAX = 125
        const val BRAKE_MAX = 1536
        const val ACCEL_MAX = 2048

        /** `android:progress` of the pedal and the "aim" bar in the layout. */
        const val PEDAL_DEFAULT = 10
        const val MAX_BRAKE_DEFAULT = 10
    }
}

sealed interface DrivingIntent {
    /** "Distance to destination" tapped (label or menu): ask for the distance. */
    data object SetDistanceToDestination : DrivingIntent

    /** The dialog was closed with OK ([double] false) or Double; [distance] as typed. */
    data class DistanceEntered(val distance: String, val double: Boolean) : DrivingIntent

    data object DismissDistanceDialog : DrivingIntent

    /** "Trip consumption" tapped (label or menu): start the trip here. */
    data object ResetTripConsumption : DrivingIntent

    /** The windshield mirror of the HUD switched on or off; remembered in the settings. */
    data class SetHudMirror(val on: Boolean) : DrivingIntent
}

sealed interface DrivingEffect

/**
 * `DrivingActivity`: the stored destination and trip start come from [settings]. [state] (the classic
 * screen) and [eco] (the modern screen) share one subscription to the car. [clock] is the time in ms
 * for the eco smoothing (monotonic); tests pass a virtual one.
 */
class DrivingViewModel(
    observeDriving: ObserveDrivingUseCase,
    private val settings: SettingsRepository,
    milesMode: Boolean,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) : MviViewModel<DrivingState, DrivingIntent, DrivingEffect>() {

    private data class Local(val destinationOdometer: Float, val tripStart: TripStart, val dialog: Boolean = false)

    private val local = MutableStateFlow(Local(settings.destinationOdometer, settings.tripStart))

    private val mirror = MutableStateFlow(settings.hudMirror)

    /**
     * The windshield mirror of the HUD: the stored setting, re-read whenever collection starts (another
     * view model may have changed it meanwhile), then changed by [DrivingIntent.SetHudMirror].
     */
    val hudMirror: StateFlow<Boolean> = flow {
        mirror.value = settings.hudMirror
        emitAll(mirror)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), settings.hudMirror)

    @Volatile
    private var values = DrivingValues()

    /** The car's values, subscribed once while either [state] or [eco] is collected. */
    private val driving: SharedFlow<DrivingValues> = observeDriving()
        .onEach { values = it }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), replay = 1)

    /**
     * The eco colour, from its own [EcoTracker] (thresholds read when collection starts). The car's
     * power and a ticker (every second, so a silent car decays to NEUTRAL) feed it in order.
     */
    val eco: StateFlow<DrivingEco> = ecoStates()

    private fun ecoStates(): StateFlow<DrivingEco> = flow {
        val tracker = EcoTracker(settings.ecoThresholds)
        var instant: Double? = null
        val inputs: Flow<EcoInput> = merge(driving.map { EcoInput.Power(it.dcPowerOut) }, ticks())
        emitAll(
            inputs.map { input ->
                val now = clock.invoke()
                val sample = when (input) {
                    is EcoInput.Power -> {
                        instant = input.kw?.takeIf { it.isFinite() }
                        tracker.update(input.kw, now)
                    }

                    EcoInput.Tick -> {
                        // a change in the settings applies within a second
                        tracker.thresholds = settings.ecoThresholds
                        tracker.tick(now)
                    }
                }
                val live = sample.state != EcoState.NEUTRAL
                DrivingEco(
                    sample.state,
                    sample.smoothedKw,
                    instant.takeIf { live },
                    sample.smoothedKw?.takeIf { live }?.let { tracker.thresholds.dynamicsOf(it) },
                )
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DrivingEco())

    override val state: StateFlow<DrivingState> = combine(driving, local) { values, local ->
        stateOf(values, local.destinationOdometer, local.tripStart, milesMode).copy(distanceDialog = local.dialog)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        stateOf(DrivingValues(), local.value.destinationOdometer, local.value.tripStart, milesMode),
    )

    /** A car power value, or the tick that lets the eco state decay when the values stop. */
    private sealed interface EcoInput {
        data class Power(val kw: Double?) : EcoInput

        data object Tick : EcoInput
    }

    private fun ticks(): Flow<EcoInput> = flow {
        while (true) {
            delay(TICK_MS)
            emit(EcoInput.Tick)
        }
    }

    override fun onIntent(intent: DrivingIntent) {
        when (intent) {
            DrivingIntent.SetDistanceToDestination ->
                // don't react if we do not have a live odo yet
                if (odometer(values) != 0f) local.update { it.copy(dialog = true) }

            is DrivingIntent.DistanceEntered -> {
                local.update { it.copy(dialog = false) }
                val distance = intent.distance.toIntOrNull() ?: return // nonsense entered: do nothing
                val destination = odometer(values) + (if (intent.double) DOUBLE * distance else distance)
                if (!destination.isNaN()) {
                    settings.destinationOdometer = destination
                    local.update { it.copy(destinationOdometer = destination) }
                }
            }

            DrivingIntent.DismissDistanceDialog -> local.update { it.copy(dialog = false) }

            DrivingIntent.ResetTripConsumption -> {
                val start = newTripStart(values) ?: return
                settings.tripStart = start
                local.update { it.copy(tripStart = start) }
            }

            is DrivingIntent.SetHudMirror -> {
                settings.hudMirror = intent.on
                mirror.value = intent.on
            }
        }
    }

    companion object {
        /** "Double": there and back. */
        private const val DOUBLE = 2

        /** How often the eco state looks at the time without a new value (ms). */
        private const val TICK_MS = 1_000L

        /** `DrivingActivity`'s trip meter values before the first update. */
        private const val NO_TRIP_VALUE = -1f

        /** A potential brake torque from here on is implausible. */
        private const val MAX_BRAKE_LIMIT = 2047

        /** Below this speed the consumption is not shown (km/h). */
        private const val MIN_SPEED = 5

        /** Per 100 km. */
        private const val PER_100 = 100.0

        /** The eco mode field when the ECO button is on. */
        private const val ECO_MODE_ON = 1.0

        /** `DrivingActivity.odo`: 0 until the odometer came. */
        private fun odometer(values: DrivingValues): Float = values.odometer?.toFloat() ?: 0f

        /** As `DrivingActivity.setSavedTripStart`: null while odometer or trip meter B are not known. */
        fun newTripStart(values: DrivingValues): TripStart? {
            val odo = odometer(values)
            val tripDistance = values.tripMeterB?.toFloat() ?: NO_TRIP_VALUE
            val tripEnergy = values.tripEnergyB?.toFloat() ?: NO_TRIP_VALUE
            val known = !odo.isNaN() && odo != 0f && isTripValue(tripDistance) && isTripValue(tripEnergy)
            return if (known) TripStart(savedTripStart = odo - tripDistance, startDistance = tripDistance, startEnergy = tripEnergy) else null
        }

        private fun isTripValue(value: Float) = !value.isNaN() && value != NO_TRIP_VALUE

        /** As `DrivingActivity.onFieldUpdateEvent` / `displayTripData` / `displayDistToDest`. */
        fun stateOf(values: DrivingValues, destinationOdometer: Float, tripStart: TripStart, milesMode: Boolean): DrivingState {
            val odo = odometer(values)
            val realSpeed = values.realSpeed ?: 0.0
            val distances = distancesToDestination(values.rangeEstimate, odo, destinationOdometer)
            return DrivingState(
                milesMode = milesMode,
                pedalProgress = values.pedal?.toInt() ?: DrivingState.PEDAL_DEFAULT,
                brakeTorqueProgress = values.totalNegativeTorque?.toInt() ?: 0,
                maxBrakeProgress = values.totalPotentialResistiveWheelsTorque?.let {
                    val potential = -(it.toInt())
                    if (potential < MAX_BRAKE_LIMIT) potential else DrivingState.MAX_BRAKE_DEFAULT
                } ?: DrivingState.MAX_BRAKE_DEFAULT,
                accelTorqueProgress = values.totalPositiveTorque?.toInt() ?: 0,
                speed = values.realSpeed?.let(::oneDecimal) ?: DrivingState.DASH,
                speedValue = values.realSpeed,
                consumption = values.dcPowerOut?.let { consumption(it, realSpeed, milesMode) } ?: DrivingState.DASH,
                distanceToDestination = distances?.first?.toString() ?: DrivingState.DASH,
                distanceAvailableAtDestination = distances?.second?.toString() ?: DrivingState.DASH,
                trip = trip(values, odo, tripStart, milesMode),
                stateOfCharge = values.stateOfCharge?.let(::oneDecimal) ?: DrivingState.DASH,
                stateOfChargeValue = values.stateOfCharge?.takeIf { it.isFinite() },
                rangeEstimate = rangeText(values.rangeEstimate),
                ecoMode = values.ecoMode == ECO_MODE_ON,
            )
        }

        /** Momentary consumption: kWh/100km from DC power and speed, or mi/kWh in miles mode. */
        fun consumption(dcPower: Double, realSpeed: Double, milesMode: Boolean): String = when {
            !milesMode && realSpeed > MIN_SPEED -> String.format(Locale.getDefault(), "%.1f", PER_100 * dcPower / realSpeed)

            // real speed has already been returned in miles, so no conversions should be done
            milesMode && dcPower != 0.0 -> String.format(Locale.getDefault(), "%.2f", realSpeed / dcPower)

            else -> DrivingState.DASH
        }

        /** The range estimate as a whole number; "-" when the car gave none. */
        fun rangeText(rangeEstimate: Double?): String = rangeEstimate?.takeIf { it.isFinite() }?.toInt()?.toString() ?: DrivingState.DASH

        /** Distance to the destination and available there; null shows "-" (no or weird values). */
        fun distancesToDestination(rangeEstimate: Double?, odo: Float, destinationOdometer: Float): Pair<Int, Int>? {
            val rangeInBat = rangeEstimate?.toInt() ?: 0
            // written as the old conditions: NaN compares false
            return when {
                !(rangeInBat > 0 && odo > 0 && destinationOdometer > 0) -> null
                !(destinationOdometer > odo) -> 0 to 0
                else -> (destinationOdometer - odo).toInt() to (rangeInBat - destinationOdometer + odo).toInt()
            }
        }

        fun trip(values: DrivingValues, odo: Float, start: TripStart, milesMode: Boolean): TripDisplay {
            if (values.tripMeterB == null && values.tripEnergyB == null) return TripDisplay.NotYet
            val tripBDistance = values.tripMeterB?.toFloat() ?: NO_TRIP_VALUE
            val tripDistance = values.tripMeterB?.let { tripBDistance - start.startDistance } ?: NO_TRIP_VALUE
            val tripEnergy = values.tripEnergyB?.let { it.toFloat() - start.startEnergy } ?: NO_TRIP_VALUE
            return when {
                (odo - tripBDistance - 1) > start.savedTripStart -> TripDisplay.Reset

                tripEnergy <= 0 || tripDistance <= 0 -> TripDisplay.Waiting

                else -> TripDisplay.Values(
                    consumption = String.format(
                        Locale.getDefault(),
                        "%.1f",
                        if (milesMode) (tripDistance / tripEnergy).toDouble() else (tripEnergy * PER_100 / tripDistance),
                    ),
                    distance = String.format(Locale.getDefault(), "%.1f", tripDistance),
                    energy = String.format(Locale.getDefault(), "%.1f", tripEnergy),
                )
            }
        }

        private fun oneDecimal(value: Double) = String.format(Locale.getDefault(), "%.1f", value)
    }
}
