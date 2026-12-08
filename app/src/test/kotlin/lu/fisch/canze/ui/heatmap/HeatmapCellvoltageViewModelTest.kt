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

        context("the cell card") {
            val voltages = listOf(4.0078125, 3.9921875) + List(70) { 4.0 }
            val spring = HeatmapCellvoltageViewModel.next(HeatmapCellvoltageState(Car.SPRING), CellVoltages(voltages, List(72) { it == 1 }))

            should("show a tapped cell, hide it on a second tap and switch to another cell") {
                HeatmapCellvoltageViewModel.toggle(null, 3) shouldBe 3
                HeatmapCellvoltageViewModel.toggle(3, 3) shouldBe null
                HeatmapCellvoltageViewModel.toggle(3, 5) shouldBe 5
            }

            should("give number, voltage, signed deviation in mV, module and balancing") {
                spring.copy(selected = 1).selectedCell shouldBe CellDetail(2, "3.992", "-8", module = 1, balancing = true)
                spring.copy(selected = 0).selectedCell shouldBe CellDetail(1, "4.008", "+8", module = 1, balancing = false)
                // 6 cells per module on a Spring
                spring.copy(selected = 7).selectedCell?.module shouldBe 2
            }

            should("have no card without a selection or outside the cells, and dashes before values") {
                spring.selectedCell shouldBe null
                spring.copy(selected = 72).selectedCell shouldBe null
                HeatmapCellvoltageState(Car.SPRING, selected = 0).selectedCell shouldBe CellDetail(1, "-", "-", module = 1, balancing = false)
            }

            should("keep the selection through new values and clear it on a second tap") {
                runTest {
                    val obd = FakeObdRepository()
                    val viewModel = HeatmapCellvoltageViewModel(ObserveCellVoltagesUseCase(obd) { Car.ZOE_Q90 }, Car.ZOE_Q90)

                    viewModel.onIntent(HeatmapCellvoltageIntent.SelectCell(4))
                    viewModel.state.first { it.selected == 4 }
                    obd.emit(mapOf(Sid.Preamble_CellVoltages1 + "16" to 4.0))
                    viewModel.state.first { it.cells[0].text.isNotEmpty() }.selected shouldBe 4

                    viewModel.onIntent(HeatmapCellvoltageIntent.SelectCell(4))
                    viewModel.state.first { it.selected == null }.selectedCell shouldBe null
                }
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
