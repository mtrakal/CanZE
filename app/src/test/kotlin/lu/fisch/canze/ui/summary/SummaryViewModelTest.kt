package lu.fisch.canze.ui.summary

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FieldCatalog
import lu.fisch.canze.domain.summary.ObserveSummaryUseCase
import lu.fisch.canze.domain.summary.SummaryItem
import lu.fisch.canze.domain.summary.SummaryLine

@OptIn(ExperimentalCoroutinesApi::class)
class SummaryViewModelTest :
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

        val catalog: FieldCatalog = mockk {
            every { changes } returns flowOf(Unit)
            every { exists(any()) } answers {
                firstArg<String>() in setOf("42e.0", ObserveSummaryUseCase.TRIP_METER_B, ObserveSummaryUseCase.TRIP_ENERGY_B)
            }
            every { unit(any()) } returns "km"
        }

        fun line(item: SummaryItem, sid: String?, value: Double, unit: String = "km") = SummaryLine(item, sid, unit, value)

        should("show the rows with dashes before the first value") {
            val state = SummaryViewModel(ObserveSummaryUseCase(FakeObdRepository(), catalog), milesMode = false).state.value

            state.rows shouldBe listOf(
                SummaryRow(SummaryItem.USER_SOC),
                SummaryRow(SummaryItem.TRIP_DISTANCE),
                SummaryRow(SummaryItem.TRIP_ENERGY),
                SummaryRow(SummaryItem.TRIP_CONSUMPTION),
            )
        }

        should("follow the values") {
            runTest {
                val obd = FakeObdRepository().apply {
                    emit(mapOf("42e.0" to 64.54, ObserveSummaryUseCase.TRIP_METER_B to 50.0, ObserveSummaryUseCase.TRIP_ENERGY_B to 7.5))
                }

                val state = SummaryViewModel(ObserveSummaryUseCase(obd, catalog), milesMode = false).state.first { it.rows[0].value != "-" }

                state.rows.map { it.value } shouldBe listOf("64.5", "50.0 km", "7.5", "15.0 kWh/100 km")
            }
        }

        should("format the values as SummaryActivity") {
            SummaryViewModel.valueText(line(SummaryItem.SPEED, "5d7.0", 88.04, "km/h")) shouldBe "88.0 km/h"
            SummaryViewModel.valueText(line(SummaryItem.USER_SOC, "42e.0", Double.NaN)) shouldBe "-"
            // 1023: range not available
            SummaryViewModel.valueText(line(SummaryItem.RANGE, ObserveSummaryUseCase.RANGE_ESTIMATE, 1023.0)) shouldBe "-"
            SummaryViewModel.valueText(line(SummaryItem.RANGE, ObserveSummaryUseCase.RANGE_ESTIMATE, 150.0)) shouldBe "150.0 km"
            // the odometer without decimals
            SummaryViewModel.valueText(line(SummaryItem.ODOMETER, ObserveSummaryUseCase.EVC_ODOMETER, 23456.7)) shouldBe "23457 km"
        }

        should("compute the trip consumption as SummaryActivity") {
            SummaryViewModel.tripConsumption(100.0, 15.0, milesMode = false) shouldBe "15.0 kWh/100 km"
            SummaryViewModel.tripConsumption(60.0, 15.0, milesMode = true) shouldBe "4.0 mi/kWh"
            SummaryViewModel.tripConsumption(0.0, 15.0, milesMode = false) shouldBe "-"
            SummaryViewModel.tripConsumption(Double.NaN, 15.0, milesMode = false) shouldBe "-"
        }
    })
