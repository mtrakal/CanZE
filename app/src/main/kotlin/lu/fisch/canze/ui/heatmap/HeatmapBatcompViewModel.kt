package lu.fisch.canze.ui.heatmap

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.heatmap.ObserveCompartmentTemperaturesUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/**
 * One heatmap cell: its [text] and how many colour ticks it is above (positive) or below the mean
 * ([delta], see `ButtonShades.heat`; 0 is the plain button colour). [underline]: the cell is balancing.
 */
@Immutable
data class HeatCell(val text: String = "", val delta: Int = 0, val underline: Boolean = false)

/** Everything the temperature heatmap draws: 12 compartments, empty until the first values. */
@Immutable
data class HeatmapBatcompState(val cells: List<HeatCell> = List(ObserveCompartmentTemperaturesUseCase.COMPARTMENTS) { HeatCell() })

/** The temperature heatmap has no user actions. */
class HeatmapBatcompViewModel(observe: ObserveCompartmentTemperaturesUseCase) : MviViewModel<HeatmapBatcompState, Nothing, Nothing>() {

    override val state: StateFlow<HeatmapBatcompState> = observe()
        .map { cells(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HeatmapBatcompState())

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** Colour ticks per °C away from the mean. */
        private const val TICKS_PER_DEGREE = 50

        /** As `HeatmapBatcompActivity`: whole degrees, coloured by the distance to the mean of all compartments. */
        fun cells(temperatures: List<Double>): HeatmapBatcompState {
            val mean = temperatures.sum() / temperatures.size
            return HeatmapBatcompState(
                temperatures.map {
                    HeatCell(String.format(Locale.getDefault(), "%.0f", it), (TICKS_PER_DEGREE * (it - mean)).toInt())
                },
            )
        }
    }
}
