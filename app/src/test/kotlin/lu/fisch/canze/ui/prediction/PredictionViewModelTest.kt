package lu.fisch.canze.ui.prediction

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.prediction.ChargingPredictor
import lu.fisch.canze.domain.prediction.ObservePredictionUseCase
import lu.fisch.canze.domain.prediction.Prediction
import lu.fisch.canze.domain.prediction.PredictionRow

@OptIn(ExperimentalCoroutinesApi::class)
class PredictionViewModelTest :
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

        val charging = Prediction(
            batteryTemperature = 18,
            stateOfCharge = 40,
            chargerPower = 22,
            rows = (1..10).map { PredictionRow(it * 2_880, 40 + 6 * it, if (it == 10) null else 100 + it, 21.04) },
        )

        should("show the layout dashes before the first prediction") {
            val viewModel = PredictionViewModel(ObservePredictionUseCase(FakeObdRepository()), mockk(relaxed = true))

            viewModel.state.value shouldBe PredictionState()
        }

        should("show a prediction as PredictionActivity") {
            val state = PredictionViewModel.stateOf(PredictionState(), charging)

            state.batteryTemperature shouldBe "18°C"
            state.stateOfCharge shouldBe "40%"
            state.acPower shouldBe "22 kW"
            state.rows.first() shouldBe PredictionTableRow("00:48", "46", "101", "21.0")
            // no range computed: the last text stays
            state.rows.last() shouldBe PredictionTableRow("08:00", "100", "-", "21.0")
            PredictionViewModel.stateOf(state.copy(rows = state.rows.map { it.copy(range = "99") }), charging).rows.last().range shouldBe "99"
        }

        should("clear the table when not charging") {
            val state = PredictionViewModel.stateOf(PredictionState(), charging.copy(chargerPower = null, rows = emptyList()))

            state.acPower shouldBe "Not charging"
            state.rows shouldBe List(10) { PredictionTableRow(time = "00:00") }
        }

        should("run the predictor on the field updates") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf("42e.0" to 40.0)) }
                val predictor = mockk<ChargingPredictor> { every { onValue(any(), any()) } returns charging }

                val state = PredictionViewModel(ObservePredictionUseCase(obd), predictor).state.first { it != PredictionState() }

                state.acPower shouldBe "22 kW"
            }
        }

        should("format the duration as hh:mm") {
            PredictionViewModel.formatTime(0) shouldBe "00:00"
            PredictionViewModel.formatTime(3_725) shouldBe "01:02"
            PredictionViewModel.formatTime(360_000) shouldBe "100:00"
        }
    })
