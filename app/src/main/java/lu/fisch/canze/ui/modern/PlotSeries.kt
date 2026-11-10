package lu.fisch.canze.ui.modern

import androidx.compose.ui.graphics.Color

/** One line of a [TimePlot]: points as (time in ms, value); a non-finite value breaks the line. */
data class PlotSeries(val points: List<Pair<Long, Double>>, val color: Color)
