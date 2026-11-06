package lu.fisch.canze.ui.battery

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.battery.BatterySerial
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository

/** The template for ViewModel tests: Kotest `ShouldSpec`, a fake repository behind the real use case. */
@OptIn(ExperimentalCoroutinesApi::class)
class BatteryViewModelTest :
    ShouldSpec({
        beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
        afterTest { Dispatchers.resetMain() }

        fun viewModel(obd: FakeObdRepository, car: Car) = BatteryViewModel(ObserveBatteryUseCase(obd) { car }, car)

        should("follow the values") {
            runTest {
                val obd = FakeObdRepository().apply {
                    emit(mapOf(ObserveBatteryUseCase.STATE_OF_HEALTH to 93.0, ObserveBatteryUseCase.SERIAL to 0x2B3C.toDouble()))
                }

                val state = viewModel(obd, Car.ZOE_R90).state.first { it.status != null }

                state.status?.stateOfHealth shouldBe 93.0
                state.serial shouldBe "Serial: 2B3C"
                state.car shouldBe Car.ZOE_R90
            }
        }

        should("show the text serial of a Spring") {
            runTest {
                val obd = FakeObdRepository().apply {
                    emit(emptyMap())
                    emitText(mapOf(ObserveBatteryUseCase.SERIAL to "VF1SPRING"))
                }

                viewModel(obd, Car.SPRING).state.first { it.status != null }.serial shouldBe "VF1SPRING"
            }
        }

        should("open the URI of a tapped link") {
            runTest {
                val viewModel = viewModel(FakeObdRepository(), Car.ZOE_R90)
                val effects = mutableListOf<BatteryEffect>()
                val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects += it } }

                viewModel.onIntent(BatteryIntent.OpenLink("http://canze.fisch.lu/qa/"))

                effects shouldBe listOf(BatteryEffect.OpenUri("http://canze.fisch.lu/qa/"))
                collecting.cancel()
            }
        }

        should("format the serial as BatteryActivity") {
            BatteryViewModel.serialText(null) shouldBe ""
            BatteryViewModel.serialText(BatterySerial.Number(0)) shouldBe "Serial: 0"
            // the old quirk: a serial starting with 26 shows an F instead
            BatteryViewModel.serialText(BatterySerial.Number(0x261234)) shouldBe "Serial:F1234"
            BatteryViewModel.serialText(BatterySerial.Text("VIN")) shouldBe "VIN"
        }
    })
