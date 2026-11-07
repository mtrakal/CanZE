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
import lu.fisch.canze.domain.heatmap.ObserveCompartmentTemperaturesUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class HeatmapBatcompViewModelTest :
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

        should("colour each compartment by its distance to the mean, 50 ticks per degree") {
            // mean 15.0
            val temperatures = listOf(16.0, 14.0, 15.5, 14.5) + List(8) { 15.0 }

            val cells = HeatmapBatcompViewModel.cells(temperatures).cells

            cells[0] shouldBe HeatCell("16", 50)
            cells[1] shouldBe HeatCell("14", -50)
            // Formatter rounds half up
            cells[2] shouldBe HeatCell("16", 25)
            cells[3] shouldBe HeatCell("15", -25)
            cells[4] shouldBe HeatCell("15", 0)
        }

        should("show NaN in the button colour without values, as the baseline") {
            HeatmapBatcompViewModel.cells(List(12) { Double.NaN }).cells.toSet() shouldBe setOf(HeatCell("NaN", 0))
        }

        should("be empty before the first values and follow the use case") {
            runTest {
                val obd = FakeObdRepository()
                val viewModel = HeatmapBatcompViewModel(ObserveCompartmentTemperaturesUseCase(obd))
                viewModel.state.value.cells.first() shouldBe HeatCell()

                obd.emit(mapOf(Sid.Preamble_CompartmentTemperatures + "32" to 20.0))

                viewModel.state.first { it.cells[0].text == "20" }.cells[1].text shouldBe "NaN"
            }
        }
    })
