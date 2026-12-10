package lu.fisch.canze.ui.consumption

import androidx.compose.runtime.Immutable
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.ui.modern.PlotAxis

/** The axes of the three modern consumption plots: left and right of each. */
@Immutable
data class ConsumptionAxes(
    val power: PlotAxis,
    val soc: PlotAxis,
    val speed: PlotAxis,
    val consumption: PlotAxis,
    val rangeDelta: PlotAxis,
    val range: PlotAxis,
) {
    companion object {
        /**
         * The ranges of the classic plots (`activity_consumption.xml` / `_mi`): the range axis is
         * longer for a ZE40 battery (Q90, R90), miles have their own speed, consumption and range axes.
         */
        fun of(car: Car, milesMode: Boolean): ConsumptionAxes {
            val ze40 = car == Car.ZOE_Q90 || car == Car.ZOE_R90
            return ConsumptionAxes(
                power = PlotAxis(POWER_MIN, POWER_MAX, ticks(POWER_MIN, POWER_MAX, POWER_STEPS)),
                soc = PlotAxis(0.0, SOC_MAX, ticks(0.0, SOC_MAX, SOC_STEPS)),
                speed = axis(if (milesMode) SPEED_MAX_MI else SPEED_MAX_KM),
                consumption = axis(if (milesMode) CONSUMPTION_MAX_MI else CONSUMPTION_MAX_KM),
                rangeDelta = (if (milesMode) DELTA_MAX_MI else DELTA_MAX_KM).let { PlotAxis(-it, it, ticks(-it, it, STEPS)) },
                range = axis(
                    when {
                        milesMode && ze40 -> RANGE_MAX_MI_ZE40
                        milesMode -> RANGE_MAX_MI
                        ze40 -> RANGE_MAX_KM_ZE40
                        else -> RANGE_MAX_KM
                    },
                ),
            )
        }

        /** 0 to [max] with five ticks. */
        private fun axis(max: Double) = PlotAxis(0.0, max, ticks(0.0, max, STEPS))

        private fun ticks(min: Double, max: Double, steps: Int) = (0..steps).map { min + (max - min) * it / steps }

        private const val STEPS = 4
        private const val POWER_MIN = -30.0
        private const val POWER_MAX = 60.0
        private const val POWER_STEPS = 3
        private const val SOC_MAX = 100.0
        private const val SOC_STEPS = 2
        private const val SPEED_MAX_KM = 160.0
        private const val SPEED_MAX_MI = 100.0
        private const val CONSUMPTION_MAX_KM = 40.0
        private const val CONSUMPTION_MAX_MI = 64.0
        private const val DELTA_MAX_KM = 12.0
        private const val DELTA_MAX_MI = 8.0
        private const val RANGE_MAX_KM = 180.0
        private const val RANGE_MAX_KM_ZE40 = 320.0
        private const val RANGE_MAX_MI = 120.0
        private const val RANGE_MAX_MI_ZE40 = 200.0
    }
}
