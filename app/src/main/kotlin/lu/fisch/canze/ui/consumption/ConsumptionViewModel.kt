package lu.fisch.canze.ui.consumption

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.consumption.ConsumptionPlotValues
import lu.fisch.canze.domain.consumption.ConsumptionValues
import lu.fisch.canze.domain.consumption.ObserveConsumptionPlotsUseCase
import lu.fisch.canze.domain.consumption.ObserveConsumptionUseCase
import lu.fisch.canze.domain.obd.StoredHistory
import lu.fisch.canze.ui.modern.PlotPoints
import lu.fisch.canze.ui.modern.appendPoint
import lu.fisch.canze.ui.modern.withStored
import lu.fisch.canze.ui.mvi.MviViewModel

/** The text right of "Instant Consumption". */
@Immutable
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
@Immutable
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
    /** The lines of the modern time plots (empty on the classic screen, its widgets poll themselves). */
    val plots: ConsumptionPlots = ConsumptionPlots(),
) {
    /** A ZOE Ph2 has no "delta with reality": its range plot is hidden. */
    val showRangePlot: Boolean get() = car != Car.ZOE_PH2
}

/** The lines of the three modern plots of the last [ConsumptionViewModel.PLOT_WINDOW_MS], [nowMs] the newest time. */
@Immutable
data class ConsumptionPlots(
    val power: PlotPoints = emptyList(),
    val soc: PlotPoints = emptyList(),
    val speed: PlotPoints = emptyList(),
    val consumption: PlotPoints = emptyList(),
    val rangeDelta: PlotPoints = emptyList(),
    val range: PlotPoints = emptyList(),
    val nowMs: Long = 0L,
) {
    /** These lines plus [values] at [now]. */
    fun next(values: ConsumptionPlotValues, now: Long): ConsumptionPlots {
        val window = ConsumptionViewModel.PLOT_WINDOW_MS
        return ConsumptionPlots(
            power = appendPoint(power, values.power, now, window),
            soc = appendPoint(soc, values.soc, now, window),
            speed = appendPoint(speed, values.speed, now, window),
            consumption = appendPoint(consumption, values.consumption, now, window),
            rangeDelta = appendPoint(rangeDelta, values.rangeDelta, now, window),
            range = appendPoint(range, values.range, now, window),
            nowMs = now,
        )
    }

    /** These lines after the [stored] history (by SID of [ObserveConsumptionPlotsUseCase]) up to [now]. */
    fun withStored(stored: Map<String, PlotPoints>, now: Long): ConsumptionPlots {
        val window = ConsumptionViewModel.PLOT_WINDOW_MS
        fun line(current: PlotPoints, sid: String) = withStored(current, stored[sid].orEmpty(), now, window)
        return copy(
            power = line(power, ObserveConsumptionPlotsUseCase.POWER),
            soc = line(soc, ObserveConsumptionPlotsUseCase.SOC),
            speed = line(speed, ObserveConsumptionPlotsUseCase.SPEED),
            consumption = line(consumption, ObserveConsumptionPlotsUseCase.CONSUMPTION),
            rangeDelta = line(rangeDelta, ObserveConsumptionPlotsUseCase.RANGE_DELTA),
            range = line(range, ObserveConsumptionPlotsUseCase.RANGE),
            nowMs = maxOf(nowMs, now),
        )
    }
}

/**
 * The consumption screen (was `ConsumptionActivity`): no user actions and no effects. With
 * [observePlots] (the modern screen) it also collects the plot lines on [clock] (wall time), starting
 * with the [history] the app kept, read on [io].
 */
class ConsumptionViewModel(
    observe: ObserveConsumptionUseCase,
    car: Car,
    milesMode: Boolean,
    observePlots: ObserveConsumptionPlotsUseCase? = null,
    clock: () -> Long = System::currentTimeMillis,
    history: StoredHistory? = null,
    io: CoroutineDispatcher = Dispatchers.IO,
) : MviViewModel<ConsumptionState, Nothing, Nothing>() {

    private val updates: Flow<(ConsumptionState) -> ConsumptionState> = merge(
        observe().map { values -> { state: ConsumptionState -> reduce(state, values) } },
        observePlots?.invoke()?.map { values -> { state: ConsumptionState -> state.copy(plots = state.plots.next(values, clock())) } }
            ?: emptyFlow(),
        history?.let { stored ->
            flow {
                val points = stored.of(ObserveConsumptionPlotsUseCase.FAST + ObserveConsumptionPlotsUseCase.SLOW)
                val now = clock()
                emit { state: ConsumptionState -> state.copy(plots = state.plots.withStored(points, now)) }
            }.flowOn(io)
        } ?: emptyFlow(),
    )

    override val state: StateFlow<ConsumptionState> = updates
        .scan(ConsumptionState(car, milesMode)) { state, update -> update(state) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ConsumptionState(car, milesMode))

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** The modern plots show the last hour: the history the app keeps, as the classic plots. */
        const val PLOT_WINDOW_MS = 60 * 60_000L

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
