package lu.fisch.canze.ui.charging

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
import lu.fisch.canze.domain.charging.ChargingHistory
import lu.fisch.canze.domain.charging.ChargingSession
import lu.fisch.canze.domain.charging.ObserveChargingHistoryUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class ChargingHistViewModelTest :
    ShouldSpec({
        val ends = listOf("Ok", "Stopped")
        val types = listOf("AC", "DC")
        val locale = Locale.getDefault()

        beforeTest {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            Locale.setDefault(Locale.US)
        }
        afterTest {
            Dispatchers.resetMain()
            Locale.setDefault(locale)
        }

        should("format as the activity") {
            val history = ChargingHistory(
                sessions = listOf(ChargingSession(12_345.4, 1.0, 0.0, 99.6, 21.0, 300.0)) + List(9) { ChargingSession() },
                totalKwh = 5_000.2,
                fullCharges = 10.0,
                partialCharges = Double.NaN,
            )

            val state = ChargingHistViewModel.next(ChargingHistState(), history, ends, types)

            state.sessions[0] shouldBe ChargingSessionTexts("12345", "Stopped", "AC", "100", "21", "300")
            state.sessions[1] shouldBe ChargingSessionTexts()
            state.totalKwh shouldBe "5000"
            state.regenKwh shouldBe "-"
            state.fullCharges shouldBe "10"
            state.partialCharges shouldBe ""
        }

        should("show three dashes without a value or outside the list") {
            val history = ChargingHistory(
                sessions = listOf(ChargingSession(Double.NaN, Double.NaN, 5.0, Double.NaN)) + List(9) { ChargingSession() },
            )

            val state = ChargingHistViewModel.next(ChargingHistState(), history, ends, types)

            state.sessions[0] shouldBe ChargingSessionTexts("", "---", "---", "", "-", "-")
        }

        should("follow the use case") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf(Sid.Counter_Full to 3.0)) }
                val viewModel = ChargingHistViewModel(ObserveChargingHistoryUseCase(obd) { Car.ZOE_R90 }, ends, types)

                viewModel.state.first { it.fullCharges != "-" }.fullCharges shouldBe "3"
            }
        }
    })
