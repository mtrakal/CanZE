package lu.fisch.canze.ui.heatmap

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.heatmap.CellVoltages
import lu.fisch.canze.domain.heatmap.ObserveCellVoltagesUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class HeatmapCellvoltageViewModelTest :
    ShouldSpec({
        val locale = Locale.getDefault()
        beforeTest {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            Locale.setDefault(Locale.US)
        }
        afterTest {
            Dispatchers.resetMain()
            Locale.setDefault(locale)
        }

        context("a Spring") {
            val start = HeatmapCellvoltageState(Car.SPRING)

            should("have 72 empty cells in rows of 6 before values") {
                start.cells.size shouldBe 72
                start.cellsPerRow shouldBe 6
                start.cells.first() shouldBe HeatCell()
                start.highest shouldBe "-"
            }

            should("colour the cells 5 ticks per mV from the mean, with highest, lowest and difference") {
                // binary fractions, so the mean is exactly 4 V: ±7.8125 mV = ±39 ticks
                val voltages = listOf(4.0078125, 3.9921875) + List(70) { 4.0 }
                val state = HeatmapCellvoltageViewModel.next(start, CellVoltages(voltages, List(72) { it == 1 }))

                state.cells[0] shouldBe HeatCell("4.008", 39)
                state.cells[1] shouldBe HeatCell("3.992", -39, underline = true)
                state.cells[3] shouldBe HeatCell("4.000", 0)
                state.highest shouldBe "4.008"
                state.lowest shouldBe "3.992"
                // 15.625 mV rounded
                state.difference shouldBe "16"
            }

            should("keep the summary without realistic values, as the baseline") {
                val state = HeatmapCellvoltageViewModel.next(start, CellVoltages(List(72) { Double.NaN }, List(72) { false }))

                state.cells.toSet() shouldBe setOf(HeatCell("NaN", 0))
                state.highest shouldBe "-"
                state.lowest shouldBe "-"
                state.difference shouldBe "-"
            }
        }

        should("have rows of 8 on a ZOE and follow the use case") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf(Sid.Preamble_CellVoltages1 + "16" to 4.0)) }
                val viewModel = HeatmapCellvoltageViewModel(ObserveCellVoltagesUseCase(obd) { Car.ZOE_Q90 }, Car.ZOE_Q90)

                val state = viewModel.state.first { it.cells[0].text.isNotEmpty() }

                state.cellsPerRow shouldBe 8
                state.cells[0].text shouldBe "4.000"
            }
        }
    })
