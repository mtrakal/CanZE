package lu.fisch.canze.ui.heatmap

import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.heatmap.CellVoltages
import lu.fisch.canze.domain.heatmap.ObserveCellVoltagesUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the voltage heatmap draws; the cells are empty and the summary "-" until the first values. */
data class HeatmapCellvoltageState(
    val car: Car,
    val cells: List<HeatCell> = List(ObserveBatteryUseCase.cellVoltageSids(car).size) { HeatCell() },
    val highest: String = "-",
    val lowest: String = "-",
    /** Highest minus lowest, mV. */
    val difference: String = "-",
) {
    /** 6 cells per row on a Spring (12 modules of 6), 8 on a ZOE (12 of 8). */
    val cellsPerRow: Int get() = cells.size / ROWS

    companion object {
        const val ROWS = 12
    }
}

/** The voltage heatmap has no user actions. */
class HeatmapCellvoltageViewModel(observe: ObserveCellVoltagesUseCase, car: Car) : MviViewModel<HeatmapCellvoltageState, Nothing, Nothing>() {

    override val state: StateFlow<HeatmapCellvoltageState> = observe()
        .scan(HeatmapCellvoltageState(car)) { previous, voltages -> next(previous, voltages) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HeatmapCellvoltageState(car))

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** Colour ticks per volt away from the mean: 1 mV is 5 ticks. */
        private const val TICKS_PER_VOLT = 5000

        /** Start values of the search for the lowest and highest cell (V). */
        private const val LOWEST_START = 5.0
        private const val HIGHEST_START = 3.0
        private const val MILLIVOLT_PER_VOLT = 1000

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
            val state = previous.copy(cells = heatCells)
            return if (highest >= lowest) {
                state.copy(
                    highest = format("%.3f", highest),
                    lowest = format("%.3f", lowest),
                    difference = format("%d", (MILLIVOLT_PER_VOLT * (highest - lowest)).roundToLong()),
                )
            } else {
                state
            }
        }

        private fun format(format: String, vararg args: Any): String = String.format(Locale.getDefault(), format, *args)
    }
}
