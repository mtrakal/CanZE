package lu.fisch.canze.ui.tires

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.messages.RecordingUserMessages
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.tires.ObserveTiresUseCase
import lu.fisch.canze.domain.tires.TpmsUseCase
import lu.fisch.canze.domain.tires.Wheel

/** `TiresActivity` as a ViewModel; the TPMS use case is a MockK mock. */
@OptIn(ExperimentalCoroutinesApi::class)
class TiresViewModelTest :
    ShouldSpec({
        val dispatcher = UnconfinedTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        val read = listOf("8A0001", "8A0002", "8A0003", "8A0004")

        class Fixture(hasTpms: Boolean = true) {
            val obd = FakeObdRepository()
            val messages = RecordingUserMessages()
            val tpms: TpmsUseCase = mockk(relaxed = true) {
                every { available } returns hasTpms
                coEvery { read() } returns read
            }
            val viewModel = TiresViewModel(ObserveTiresUseCase(obd), tpms, messages, TestDispatcherProvider(dispatcher))
        }

        fun tpmsState(state: Double) = mapOf(ObserveTiresUseCase.TPMS_STATE to state)

        should("start with the fields and buttons disabled") {
            val state = Fixture().viewModel.state.value

            state.tpmsEnabled shouldBe false
            state.ids shouldBe List(4) { "000000" }
        }

        should("enable the TPMS controls and read the ids when the car has TPMS") {
            runTest(dispatcher) {
                val f = Fixture()
                val collecting = launch { f.viewModel.state.collect {} }

                f.obd.emit(tpmsState(1.0))

                f.viewModel.state.value.tpmsEnabled shouldBe true
                f.viewModel.state.value.ids shouldBe read
                coVerify(exactly = 1) { f.tpms.read() }
                // the same state again changes nothing
                f.obd.emit(tpmsState(1.0) + (ObserveTiresUseCase.MISADAPTION to 0.0))
                coVerify(exactly = 1) { f.tpms.read() }
                collecting.cancel()
            }
        }

        should("say once that there is no TPMS") {
            runTest(dispatcher) {
                val f = Fixture()
                val collecting = launch { f.viewModel.state.collect {} }

                f.obd.emit(tpmsState(0.0))

                f.viewModel.state.value.tpmsEnabled shouldBe false
                f.messages.messages shouldBe listOf<UserMessage>(UserMessage.Text("Your car has no TPMS system"))
                collecting.cancel()
            }
        }

        should("ignore the TPMS state without a BCM or a dongle") {
            runTest(dispatcher) {
                val f = Fixture(hasTpms = false)
                val collecting = launch { f.viewModel.state.collect {} }

                f.obd.emit(tpmsState(1.0))

                f.viewModel.state.value.tpmsEnabled shouldBe false
                coVerify(exactly = 0) { f.tpms.read() }
                collecting.cancel()
            }
        }

        should("edit, swap, write and save the ids") {
            runTest(dispatcher) {
                val f = Fixture()
                val collecting = launch { f.viewModel.state.collect {} }

                f.viewModel.onIntent(TiresIntent.EditId(Wheel.REAR_LEFT, "123"))
                f.viewModel.state.value.ids shouldBe listOf("000000", "000000", "000000", "123")

                f.viewModel.onIntent(TiresIntent.Swap)
                f.viewModel.state.value.ids shouldBe listOf("800123", "800000", "800000", "800000")

                f.viewModel.onIntent(TiresIntent.Write)
                coVerify { f.tpms.write(listOf("800123", "800000", "800000", "800000")) }

                f.viewModel.onIntent(TiresIntent.Save("A"))
                verify { f.tpms.save("A", listOf("800123", "800000", "800000", "800000")) }
                collecting.cancel()
            }
        }

        should("load a set") {
            runTest(dispatcher) {
                val f = Fixture()
                val collecting = launch { f.viewModel.state.collect {} }
                every { f.tpms.load("B") } returns listOf("1", "2", "3", "4")

                f.viewModel.onIntent(TiresIntent.Load("B"))

                f.viewModel.state.value.ids shouldBe listOf("1", "2", "3", "4")
                collecting.cancel()
            }
        }
    })
