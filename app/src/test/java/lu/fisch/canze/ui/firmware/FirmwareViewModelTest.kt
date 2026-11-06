package lu.fisch.canze.ui.firmware

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FirmwareViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val obd = FakeObdRepository()
    private val frames = FakeFrameDefinitions()
    private val poller = FakePollerControl()
    private val dump = FakeFirmwareDump()
    private val store = ViewModelStore()

    private val evc = FirmwareEcu("EVC", "Electric Vehicle Controller EVC", 0x7ec, false, "5003")
    private val lbc = FirmwareEcu("LBC", "Lithium Battery Controller", 0x7bb, false, "5003")

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(kind: FirmwareKind = FirmwareKind.FIRMWARE, ecus: List<FirmwareEcu> = listOf(evc, lbc), cleanup: CoroutineScope = TestScope(dispatcher)): FirmwareViewModel {
        val useCase = FirmwareUseCase(obd, frames, FakeFirmwareDefinitions(ecus), poller, dump, RecordingUserMessages(), {})
        val factory = viewModelFactory { initializer { FirmwareViewModel(useCase, kind, cleanup, dispatcher) } }
        return ViewModelProvider.create(store, factory)[FirmwareViewModel::class]
    }

    @Test
    fun theFirmwareScreenListsTheEcusAndStopsThePoller() {
        val state = viewModel().state.value

        assertEquals(listOf("EVC (Electric Vehicle Controller EVC)", "LBC (Lithium Battery Controller)"), state.ecus)
        assertEquals(listOf("stop"), poller.calls)
    }

    @Test
    fun theTestScreensListNothing() {
        assertTrue(viewModel(FirmwareKind.TWIZY).state.value.ecus.isEmpty())
    }

    @Test
    fun tappingAnEcuShowsItsVersions() {
        val identification = FrameId(0x7bb, "6180")
        frames.define(identification, FrameField(56, 63, false, "", 7.0))
        obd.answers[identification] = ObdResponse.Data("6180")
        val viewModel = viewModel()

        viewModel.onIntent(FirmwareIntent.SelectEcu(1))

        val state = viewModel.state.value
        assertEquals(1, state.selected)
        assertEquals(listOf("LBC, diagVersion:07", "", "", ""), state.versions)
    }

    @Test
    fun writeAll_showsTheSpinnerUntilDone() {
        val viewModel = viewModel()

        viewModel.onIntent(FirmwareIntent.WriteAll)

        assertFalse(viewModel.state.value.dumping)
        assertEquals(listOf("stop", "initDevice"), poller.calls)
        assertEquals(1, dump.opened)
    }

    @Test
    fun writeAll_spinnerStaysWhenTheDongleDoesNotInitialise() {
        poller.initialises = false
        val viewModel = viewModel()

        viewModel.onIntent(FirmwareIntent.WriteAll)

        assertTrue(viewModel.state.value.dumping)
    }

    @Test
    fun afterADump_tappingAnEcuDoesNothing() {
        val viewModel = viewModel()
        viewModel.onIntent(FirmwareIntent.WriteAll)

        viewModel.onIntent(FirmwareIntent.SelectEcu(0))

        assertNull(viewModel.state.value.selected)
    }

    @Test
    fun moreEcusThanLines_toastsNoView() = runTest(dispatcher) {
        val many = (0 until 31).map { FirmwareEcu("E$it", "Ecu $it", 0x700 + it, false, "") }
        val viewModel = viewModel(ecus = many)
        val effects = mutableListOf<FirmwareEffect>()
        val collecting = launch { viewModel.effects.collect { effects += it } }

        assertEquals(29, viewModel.state.value.ecus.size)
        assertEquals(listOf(FirmwareEffect.NoView(29), FirmwareEffect.NoView(29)), effects)
        collecting.cancel()
    }

    @Test
    fun closingTheScreenRestartsThePoller() {
        viewModel()

        store.clear()

        assertEquals(listOf("stop", "restart"), poller.calls)
    }
}
