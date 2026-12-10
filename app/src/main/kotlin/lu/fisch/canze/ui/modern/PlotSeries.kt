package lu.fisch.canze.ui.modern

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * One line of a [TimePlot]: points as (time in ms, value); a non-finite value breaks the line.
 * A [right] series follows the right axis of the plot and is dashed; the full-screen plot shows its
 * [label] in the legend.
 */
@Immutable
data class PlotSeries(val points: List<Pair<Long, Double>>, val color: Color, val right: Boolean = false, val label: String = "")

/** A value axis of a [TimePlot]: [min] at the bottom, [max] at the top, a label at every tick. */
@Immutable
data class PlotAxis(val min: Double, val max: Double, val ticks: List<Double>)
