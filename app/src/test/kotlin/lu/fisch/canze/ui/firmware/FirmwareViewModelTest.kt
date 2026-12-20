package lu.fisch.canze.ui.firmware

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.firmware.FakeFirmwareDefinitions
import lu.fisch.canze.domain.firmware.FakeFirmwareDump
import lu.fisch.canze.domain.firmware.FirmwareEcu
import lu.fisch.canze.domain.firmware.FirmwareKind
import lu.fisch.canze.domain.firmware.FirmwareUseCase
import lu.fisch.canze.domain.messages.RecordingUserMessages
import lu.fisch.canze.domain.obd.FakeFrameDefinitions
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FakePollerControl
import lu.fisch.canze.domain.obd.FrameField
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

@OptIn(ExperimentalCoroutinesApi::class)
class FirmwareViewModelTest :
    ShouldSpec({
        val dispatcher = UnconfinedTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        val evc = FirmwareEcu("EVC", "Electric Vehicle Controller EVC", 0x7ec, false, "5003")
        val lbc = FirmwareEcu("LBC", "Lithium Battery Controller", 0x7bb, false, "5003")

        /** Fresh fakes and a ViewModel in its own store for every test. */
        class Fixture(kind: FirmwareKind = FirmwareKind.FIRMWARE, ecus: List<FirmwareEcu> = listOf(evc, lbc)) {
            val obd = FakeObdRepository()
            val frames = FakeFrameDefinitions()
            val poller = FakePollerControl()
            val dump = FakeFirmwareDump()
            val store = ViewModelStore()
            private val useCase = FirmwareUseCase(obd, frames, FakeFirmwareDefinitions(ecus), poller, dump, RecordingUserMessages(), {})
            private val factory = viewModelFactory {
                initializer { FirmwareViewModel(useCase, kind, TestScope(dispatcher), TestDispatcherProvider(dispatcher)) }
            }
            val viewModel by lazy { ViewModelProvider.create(store, factory)[FirmwareViewModel::class] }
        }

        should("list the ECUs and stop the poller") {
            val f = Fixture()

            f.viewModel.state.value.ecus shouldBe listOf("EVC (Electric Vehicle Controller EVC)", "LBC (Lithium Battery Controller)")
            f.poller.calls shouldBe listOf("stop")
        }

        should("list nothing on the test screens") {
            Fixture(FirmwareKind.TWIZY).viewModel.state.value.ecus.shouldBeEmpty()
        }

        should("show the versions of a tapped ECU") {
            val f = Fixture()
            val identification = FrameId(0x7bb, "6180")
            f.frames.define(identification, FrameField(56, 63, false, "", 7.0))
            f.obd.answers[identification] = ObdResponse.Data("6180")

            f.viewModel.onIntent(FirmwareIntent.SelectEcu(1))

            f.viewModel.state.value.selected shouldBe 1
            f.viewModel.state.value.versions shouldBe listOf("LBC, diagVersion:07", "", "", "")
        }

        should("show the spinner until the dump is written") {
            val f = Fixture()

            f.viewModel.onIntent(FirmwareIntent.WriteAll)

            f.viewModel.state.value.dumping shouldBe false
            f.poller.calls shouldBe listOf("stop", "initDevice")
            f.dump.opened shouldBe 1
        }

        should("keep the spinner when the dongle does not initialise") {
            val f = Fixture()
            f.poller.initialises = false

            f.viewModel.onIntent(FirmwareIntent.WriteAll)

            f.viewModel.state.value.dumping shouldBe true
        }

        should("ignore taps on ECUs after a dump") {
            val f = Fixture()
            f.viewModel.onIntent(FirmwareIntent.WriteAll)

            f.viewModel.onIntent(FirmwareIntent.SelectEcu(0))

            f.viewModel.state.value.selected shouldBe null
        }

        should("toast No view for ECUs beyond the 29 lines") {
            runTest(dispatcher) {
                val many = (0 until 31).map { FirmwareEcu("E$it", "Ecu $it", 0x700 + it, false, "") }
                val viewModel = Fixture(ecus = many).viewModel
                val effects = mutableListOf<FirmwareEffect>()
                val collecting = launch { viewModel.effects.collect { effects += it } }

                viewModel.state.value.ecus.size shouldBe FirmwareViewModel.ECU_LINES
                effects shouldBe listOf(FirmwareEffect.NoView(29), FirmwareEffect.NoView(29))
                collecting.cancel()
            }
        }

        should("restart the poller when the screen closes") {
            val f = Fixture()
            f.viewModel

            f.store.clear()

            f.poller.calls shouldBe listOf("stop", "restart")
        }
    })
