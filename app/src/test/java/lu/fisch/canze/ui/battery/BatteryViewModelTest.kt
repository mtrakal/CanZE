package lu.fisch.canze.ui.battery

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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** The template for ViewModel tests: a fake repository behind the real use case. */
@OptIn(ExperimentalCoroutinesApi::class)
class BatteryViewModelTest {
    private val obd = FakeObdRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(car: Car) = BatteryViewModel(ObserveBatteryUseCase(obd) { car }, car)

    @Test
    fun theStateFollowsTheValues() = runTest {
        obd.emit(mapOf(ObserveBatteryUseCase.STATE_OF_HEALTH to 93.0, ObserveBatteryUseCase.SERIAL to 0x2B3C.toDouble()))
        val viewModel = viewModel(Car.ZOE_R90)

        val state = viewModel.state.first { it.status != null }

        assertEquals(93.0, state.status!!.stateOfHealth, 0.0)
        assertEquals("Serial: 2B3C", state.serial)
        assertEquals(Car.ZOE_R90, state.car)
    }

    @Test
    fun aSpringShowsItsTextSerial() = runTest {
        obd.emit(emptyMap())
        obd.emitText(mapOf(ObserveBatteryUseCase.SERIAL to "VF1SPRING"))

        val state = viewModel(Car.SPRING).state.first { it.status != null }

        assertEquals("VF1SPRING", state.serial)
    }

    @Test
    fun aLinkIntentOpensTheUri() = runTest {
        val viewModel = viewModel(Car.ZOE_R90)
        val effects = mutableListOf<BatteryEffect>()
        val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects += it } }

        viewModel.onIntent(BatteryIntent.OpenLink("http://canze.fisch.lu/qa/"))

        assertEquals(listOf<BatteryEffect>(BatteryEffect.OpenUri("http://canze.fisch.lu/qa/")), effects)
        collecting.cancel()
    }

    @Test
    fun serialText_asBatteryActivity() {
        assertEquals("", BatteryViewModel.serialText(null))
        assertEquals("Serial: 0", BatteryViewModel.serialText(BatterySerial.Number(0)))
        // the old quirk: a serial starting with 26 shows an F instead
        assertEquals("Serial:F1234", BatteryViewModel.serialText(BatterySerial.Number(0x261234)))
        assertEquals("VIN", BatteryViewModel.serialText(BatterySerial.Text("VIN")))
    }
}
