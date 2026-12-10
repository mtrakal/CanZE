package lu.fisch.canze.domain.heatmap

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.ObdRepository

/** The cell voltages, V (NaN while the car has not sent one), and which cells are balancing. */
@Immutable
data class CellVoltages(val voltages: List<Double>, val balancing: List<Boolean>)

/**
 * The cell voltages of the current car (was `HeatmapCellvoltageActivity`), as often as their frames
 * come: 96 cells on a ZOE, 72 on a Spring. The ZOE also reports a balancing bit per cell (12
 * bytes, the highest bit is the first cell); the Spring LBC has none.
 */
class ObserveCellVoltagesUseCase(private val obd: ObdRepository, private val car: () -> Car) {
    operator fun invoke(): Flow<CellVoltages> {
        val car = car()
        val cells = ObserveBatteryUseCase.cellVoltageSids(car)
        val balancing: Flow<List<Boolean>> = if (car == Car.SPRING) {
            flowOf(List(cells.size) { false })
        } else {
            obd.observe(BALANCING_BYTES, ObdRepository.INTERVAL_FRAME_RATE).map { values ->
                BALANCING_BYTES.flatMap { balancingBits(values[it] ?: Double.NaN) }
            }
        }
        return combine(obd.observe(cells, ObdRepository.INTERVAL_FRAME_RATE), balancing) { values, bits ->
            CellVoltages(cells.map { values[it] ?: Double.NaN }, bits)
        }
    }

    companion object {
        private const val CELLS_PER_BYTE = 8
        private const val FIRST_CELL_BIT = 0x80
        private const val FIRST_BYTE = 2

        /** Bytes 2 to 13 of the balancing frame (start bits 16 to 104). */
        val BALANCING_BYTES: List<String> = (0 until 12).map { Sid.Preamble_BalancingBytes + ((it + FIRST_BYTE) * CELLS_PER_BYTE) }

        /** The 8 cells of one balancing byte, first cell in the highest bit (no value counts as 0). */
        fun balancingBits(value: Double): List<Boolean> {
            val byte = value.toInt()
            return (0 until CELLS_PER_BYTE).map { (byte and (FIRST_CELL_BIT shr it)) != 0 }
        }
    }
}
