package lu.fisch.canze.ui.heatmap

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.heatmap.CellVoltages
import lu.fisch.canze.domain.heatmap.ObserveCellVoltagesUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the voltage heatmap draws; the cells are empty and the summary "-" until the first values. */
@Immutable
data class HeatmapCellvoltageState(
    val car: Car,
    val cells: List<HeatCell> = List(ObserveBatteryUseCase.cellVoltageSids(car).size) { HeatCell() },
    val highest: String = "-",
    val lowest: String = "-",
    /** Highest minus lowest, mV. */
    val difference: String = "-",
    /** The last voltages (V), for the details of the selected cell; empty until the first values. */
    val voltages: List<Double> = emptyList(),
    /** Index of the cell tapped in the modern heatmap, null: no cell card. */
    val selected: Int? = null,
) {
    /** 6 cells per row on a Spring (12 modules of 6), 8 on a ZOE (12 of 8). */
    val cellsPerRow: Int get() = cells.size / ROWS

    /** The card of the [selected] cell; null without a selection or with an index outside the cells. */
    val selectedCell: CellDetail?
        get() {
            val index = selected ?: return null
            val cell = cells.getOrNull(index) ?: return null
            val voltage = voltages.getOrNull(index)
            val mean = voltages.average()
            val deviation = if (voltage != null && voltage.isFinite() && mean.isFinite()) {
                String.format(Locale.getDefault(), "%+d", (MILLIVOLT_PER_VOLT * (voltage - mean)).roundToLong())
            } else {
                "-"
            }
            return CellDetail(
                number = index + 1,
                voltage = cell.text.ifEmpty { "-" },
                deviation = deviation,
                module = index / cellsPerRow.coerceAtLeast(1) + 1,
                balancing = cell.underline,
            )
        }

    companion object {
        const val ROWS = 12
        internal const val MILLIVOLT_PER_VOLT = 1000
    }
}

/**
 * The card under the modern heatmap: cell [number] (from 1), [voltage] (V, as in the cell), the
 * [deviation] from the mean of all cells (signed mV), the [module] (row, from 1) and [balancing].
 */
@Immutable
data class CellDetail(val number: Int, val voltage: String, val deviation: String, val module: Int, val balancing: Boolean)

/** What the user does on the voltage heatmap. */
sealed interface HeatmapCellvoltageIntent {
    /** A tap on the cell [index]: shows its card, hides it on the selected cell, switches on another one. */
    data class SelectCell(val index: Int) : HeatmapCellvoltageIntent
}

/** The voltage heatmap; the modern style selects a cell for its card. */
class HeatmapCellvoltageViewModel(observe: ObserveCellVoltagesUseCase, car: Car) :
    MviViewModel<HeatmapCellvoltageState, HeatmapCellvoltageIntent, Nothing>() {

    private val selection = MutableStateFlow<Int?>(null)

    override val state: StateFlow<HeatmapCellvoltageState> = combine(
        observe().scan(HeatmapCellvoltageState(car)) { previous, voltages -> next(previous, voltages) },
        selection,
    ) { values, selected -> values.copy(selected = selected) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HeatmapCellvoltageState(car))

    override fun onIntent(intent: HeatmapCellvoltageIntent) {
        when (intent) {
            is HeatmapCellvoltageIntent.SelectCell -> selection.value = toggle(selection.value, intent.index)
        }
    }

    companion object {
        /** The same cell again hides the card, another cell switches to it. */
        fun toggle(selected: Int?, tapped: Int): Int? = if (selected == tapped) null else tapped

        /** Colour ticks per volt away from the mean: 1 mV is 5 ticks. */
        private const val TICKS_PER_VOLT = 5000

        /** Start values of the search for the lowest and highest cell (V). */
        private const val LOWEST_START = 5.0
        private const val HIGHEST_START = 3.0

        /**
         * As `HeatmapCellvoltageActivity`: three decimals, coloured by the distance to the mean of all
         * cells, underlined while balancing; highest, lowest and their difference only when the values
         * are realistic (highest ≥ lowest, so never with NaN), else the previous texts stay.
         */
        fun next(previous: HeatmapCellvoltageState, cells: CellVoltages): HeatmapCellvoltageState {
            val voltages = cells.voltages
            val mean = voltages.sum() / voltages.size
            var lowest = LOWEST_START
            var highest = HIGHEST_START
            for (v in voltages) {
                if (v < lowest) lowest = v
                if (v > highest) highest = v
            }
            val heatCells = voltages.mapIndexed { i, v ->
                HeatCell(format("%.3f", v), (TICKS_PER_VOLT * (v - mean)).toInt(), cells.balancing.getOrElse(i) { false })
            }
            val state = previous.copy(cells = heatCells, voltages = voltages)
            return if (highest >= lowest) {
                state.copy(
                    highest = format("%.3f", highest),
                    lowest = format("%.3f", lowest),
                    difference = format("%d", (HeatmapCellvoltageState.MILLIVOLT_PER_VOLT * (highest - lowest)).roundToLong()),
                )
            } else {
                state
            }
        }

        private fun format(format: String, vararg args: Any): String = String.format(Locale.getDefault(), format, *args)
    }
}
