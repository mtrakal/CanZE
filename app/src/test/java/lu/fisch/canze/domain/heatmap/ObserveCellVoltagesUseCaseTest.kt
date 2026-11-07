package lu.fisch.canze.domain.heatmap

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveCellVoltagesUseCaseTest :
    ShouldSpec({
        should("read 96 cells and their balancing bits on a ZOE, at the frame rate") {
            val obd = FakeObdRepository().apply {
                emit(
                    mapOf(
                        Sid.Preamble_CellVoltages1 + "16" to 3.912,
                        Sid.Preamble_CellVoltages2 + "16" to 3.915,
                        Sid.Preamble_CellVoltages2 + "544" to 3.901,
                        // first byte: cells 1 and 8 balancing; last byte: cell 96
                        Sid.Preamble_BalancingBytes + "16" to 0x81.toDouble(),
                        Sid.Preamble_BalancingBytes + "104" to 0x01.toDouble(),
                    ),
                )
            }

            val cells = ObserveCellVoltagesUseCase(obd) { Car.ZOE_R90 }().first()

            cells.voltages shouldHaveSize 96
            cells.voltages[0] shouldBe 3.912
            cells.voltages[62] shouldBe 3.915
            cells.voltages[95] shouldBe 3.901
            cells.voltages[1].shouldBeNaN()
            cells.balancing shouldHaveSize 96
            cells.balancing.withIndex().filter { it.value }.map { it.index } shouldBe listOf(0, 7, 95)
            obd.intervals shouldBe listOf(0, 0)
        }

        should("read 72 cells and no balancing on a Spring") {
            val obd = FakeObdRepository().apply { emit(emptyMap()) }

            val cells = ObserveCellVoltagesUseCase(obd) { Car.SPRING }().first()

            cells.voltages shouldHaveSize 72
            cells.balancing shouldBe List(72) { false }
            obd.observed.single() shouldHaveSize 72
        }

        should("take the first cell from the highest bit, no value as 0") {
            ObserveCellVoltagesUseCase.balancingBits(0x40.toDouble()) shouldBe listOf(false, true, false, false, false, false, false, false)
            ObserveCellVoltagesUseCase.balancingBits(Double.NaN) shouldBe List(8) { false }
        }
    })
