package lu.fisch.canze.ui.climatech

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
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
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.clima.ClimaPlotValues
import lu.fisch.canze.domain.clima.ClimaTechValues
import lu.fisch.canze.domain.clima.ObserveClimaPlotsUseCase
import lu.fisch.canze.domain.clima.ObserveClimaTechUseCase
import lu.fisch.canze.domain.obd.FieldReading
import lu.fisch.canze.domain.obd.StoredHistory
import lu.fisch.canze.ui.modern.PlotPoints
import lu.fisch.canze.ui.modern.appendPoint
import lu.fisch.canze.ui.modern.withStored
import lu.fisch.canze.ui.mvi.MviViewModel

/** `@string/default_Dash`: a value before its first update. */
private const val NO_VALUE = "-"

/** One line of the table: label and value. */
@Immutable
data class ClimaRow(@StringRes val label: Int, val value: String = NO_VALUE)

/** Everything the climate screen draws besides its time plots. */
@Immutable
data class ClimaTechState(
    val car: Car,
    val rows: List<ClimaRow> = ClimaTechViewModel.emptyRows(car),
    val values: ClimaTechValues? = null,
    /** The lines of the modern time plots (empty on the classic screen, its widgets poll themselves). */
    val plots: ClimaPlots = ClimaPlots(),
)

/** The lines of the modern plots of the last [ClimaTechViewModel.PLOT_WINDOW_MS], [nowMs] the newest time. */
@Immutable
data class ClimaPlots(
    val compressorPower: PlotPoints = emptyList(),
    val compressorState: PlotPoints = emptyList(),
    val external: PlotPoints = emptyList(),
    val internal: PlotPoints = emptyList(),
    val setpoint: PlotPoints = emptyList(),
    val battery: PlotPoints = emptyList(),
    val nowMs: Long = 0L,
) {
    /** These lines plus [values] at [now]. */
    fun next(values: ClimaPlotValues, now: Long): ClimaPlots {
        val window = ClimaTechViewModel.PLOT_WINDOW_MS
        return ClimaPlots(
            compressorPower = appendPoint(compressorPower, values.compressorPower, now, window),
            compressorState = appendPoint(compressorState, values.compressorState, now, window),
            external = appendPoint(external, values.external, now, window),
            internal = appendPoint(internal, values.internal, now, window),
            setpoint = appendPoint(setpoint, values.setpoint, now, window),
            battery = appendPoint(battery, values.battery, now, window),
            nowMs = now,
        )
    }

    /** These lines after the [stored] history (by SID of [ObserveClimaPlotsUseCase]) up to [now]. */
    fun withStored(stored: Map<String, PlotPoints>, now: Long): ClimaPlots {
        fun line(current: PlotPoints, sid: String) = withStored(current, stored[sid].orEmpty(), now, ClimaTechViewModel.PLOT_WINDOW_MS)
        return copy(
            compressorPower = line(compressorPower, ObserveClimaPlotsUseCase.COMPRESSOR_POWER),
            compressorState = line(compressorState, ObserveClimaPlotsUseCase.COMPRESSOR_STATE),
            external = line(external, ObserveClimaPlotsUseCase.EXTERNAL),
            internal = line(internal, ObserveClimaPlotsUseCase.INTERNAL),
            setpoint = line(setpoint, ObserveClimaPlotsUseCase.SETPOINT),
            battery = line(battery, ObserveClimaPlotsUseCase.BATTERY),
            nowMs = maxOf(nowMs, now),
        )
    }
}

/** The status texts of the HVAC values (`R.array.list_*`, the Ph2 variants on a Ph2). */
@Immutable
data class ClimaStatusLists(val cooling: List<String>, val conditioning: List<String>, val climate: List<String>) {
    companion object {
        fun load(resources: Resources, car: Car): ClimaStatusLists {
            val ph2 = car == Car.ZOE_PH2
            return ClimaStatusLists(
                cooling = resources.getStringArray(R.array.list_CoolingStatus).toList(),
                conditioning = resources.getStringArray(if (ph2) R.array.list_ConditioningStatusPh2 else R.array.list_ConditioningStatus).toList(),
                climate = resources.getStringArray(if (ph2) R.array.list_ClimateStatusPh2 else R.array.list_ClimateStatus).toList(),
            )
        }
    }
}

/**
 * The climate screen (was `ClimaTechActivity`): no user actions and no effects. With [observePlots]
 * (the modern screen) it also collects the plot lines on [clock] (wall time), starting with the
 * [history] the app kept, read on [io].
 */
class ClimaTechViewModel(
    observe: ObserveClimaTechUseCase,
    car: Car,
    lists: ClimaStatusLists,
    observePlots: ObserveClimaPlotsUseCase? = null,
    clock: () -> Long = System::currentTimeMillis,
    history: StoredHistory? = null,
    io: CoroutineDispatcher = Dispatchers.IO,
) : MviViewModel<ClimaTechState, Nothing, Nothing>() {

    private val updates: Flow<(ClimaTechState) -> ClimaTechState> = merge(
        observe().map { values -> { state: ClimaTechState -> reduce(state, values, lists) } },
        observePlots?.invoke()?.map { values -> { state: ClimaTechState -> state.copy(plots = state.plots.next(values, clock())) } }
            ?: emptyFlow(),
        history?.let { stored ->
            flow {
                val points = stored.of(ObserveClimaPlotsUseCase.COMPRESSOR + ObserveClimaPlotsUseCase.TEMPERATURES + ObserveClimaPlotsUseCase.SETPOINT)
                val now = clock()
                emit { state: ClimaTechState -> state.copy(plots = state.plots.withStored(points, now)) }
            }.flowOn(io)
        } ?: emptyFlow(),
    )

    override val state: StateFlow<ClimaTechState> = updates
        .scan(ClimaTechState(car)) { state, update -> update(state) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ClimaTechState(car))

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** The modern plots show the last hour (the history the app keeps). */
        const val PLOT_WINDOW_MS = 60 * 60_000L

        private val HVAC_LABELS = listOf(
            R.string.label_EngineFanSpeed,
            R.string.label_DcPwr,
            R.string.label_HVCoolingState,
            R.string.label_HVEvaporationTemp,
            R.string.label_ACPressure,
            R.string.label_HVBatConditioningMode,
            R.string.label_ClimaLoopMode,
        )
        private const val POWER_ROW = 1
        private const val COOLING_ROW = 2
        private const val CONDITIONING_ROW = 5
        private const val LOOP_ROW = 6

        private val SPRING_LABELS = listOf(
            R.string.label_DcPwr, R.string.label_ClimBlowerSpeed, R.string.label_ClimACConsumption,
            R.string.label_ClimACCompressorState, R.string.label_ClimACCompressorAuth, R.string.label_ClimACCompressorRPM,
            R.string.label_ClimACCompressorVoltage, R.string.label_ClimACCompressorTemp, R.string.label_ClimACCompressorError,
            R.string.label_ClimACCompressorInterlock, R.string.label_FreonPressure, R.string.label_BCBWaterTemp,
            R.string.label_BCBInternalTemp, R.string.label_HeatWaterTemp, R.string.label_ClimSetpoint,
            R.string.label_FanCabinStatus, R.string.label_ETSState, R.string.label_FanActivation, R.string.label_EngineFanSpeedCounter,
        )

        /** The rows before any value: the Spring table, or the HVAC table (Ph2: thermal comfort power instead of DC power). */
        fun emptyRows(car: Car): List<ClimaRow> = when (car) {
            Car.SPRING -> SPRING_LABELS.map { ClimaRow(it) }
            Car.ZOE_PH2 -> HVAC_LABELS.mapIndexed { row, label -> ClimaRow(if (row == POWER_ROW) R.string.label_ThermalComfortPower else label) }
            else -> HVAC_LABELS.map { ClimaRow(it) }
        }

        /** As `ClimaTechActivity.onFieldUpdateEvent`: a status outside its list keeps the last text. */
        fun reduce(state: ClimaTechState, values: ClimaTechValues, lists: ClimaStatusLists): ClimaTechState {
            val rows = state.rows
            val texts = when (values) {
                is ClimaTechValues.Spring -> ObserveClimaTechUseCase.SPRING_FIELDS.mapIndexed { row, sid ->
                    values.readings[sid]?.let(::springText) ?: rows[row].value
                }

                is ClimaTechValues.Hvac -> listOf(
                    oneDecimal(values.engineFanSpeed),
                    oneDecimal(values.climatePower),
                    lists.cooling.getOrNull(values.coolingState.toInt()) ?: rows[COOLING_ROW].value,
                    oneDecimal(values.evaporationTemperature),
                    oneDecimal(values.pressure),
                    lists.conditioning.getOrNull(values.conditioningMode.toInt()) ?: rows[CONDITIONING_ROW].value,
                    lists.climate.getOrNull(values.loopMode.toInt()) ?: rows[LOOP_ROW].value,
                )
            }
            return state.copy(rows = rows.zip(texts) { row, text -> row.copy(value = text) }, values = values)
        }

        private fun oneDecimal(value: Double) = String.format(Locale.getDefault(), "%.1f", value)

        /** As `ClimaTechActivity.showSpringField`: "-" without a value, the list text after "n:", else the field's decimals. */
        fun springText(reading: FieldReading): String {
            val entry = reading.listEntry
            return when {
                reading.value.isNaN() -> NO_VALUE
                entry != null -> entry.substringAfter(':')
                else -> String.format(Locale.getDefault(), "%." + reading.decimals + "f", reading.value)
            }
        }
    }
}
