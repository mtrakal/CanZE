package lu.fisch.canze.ui.components.widgets

import androidx.compose.ui.graphics.Color
import lu.fisch.canze.ui.theme.ChartColors

/** A battery temperature bar: its colour tells cold, normal, warm and hot. */
internal object BatteryBarGeometry {
    /** The fill colour of [value] (°C). */
    fun color(value: Int, palette: ChartColors): Color = when {
        value < FROZEN -> Color.Black
        value < 0 -> palette.blue
        value < COOL -> palette.gray
        value < WARM -> palette.green
        value < HOT -> palette.yellow
        else -> palette.red
    }

    /** The filled height of [value] on [min]..[max], not clamped. */
    fun fillHeight(value: Int, min: Int, max: Int, height: Int): Int = ((value - min) / (max - min).toDouble() * (height - 1)).toInt()

    private const val FROZEN = -20
    private const val COOL = 15
    private const val WARM = 22
    private const val HOT = 25
}
