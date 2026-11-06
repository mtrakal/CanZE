package lu.fisch.canze.ui.charging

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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChargingHistViewModelTest {
    private val ends = listOf("Ok", "Stopped")
    private val types = listOf("AC", "DC")
    private lateinit var locale: Locale

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        locale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        Locale.setDefault(locale)
    }

    @Test
    fun formatsAsTheActivity() {
        val history = ChargingHistory(
            sessions = listOf(ChargingSession(12_345.4, 1.0, 0.0, 99.6, 21.0, 300.0)) + List(9) { ChargingSession() },
            totalKwh = 5_000.2,
            fullCharges = 10.0,
            partialCharges = Double.NaN,
        )

        val state = ChargingHistViewModel.next(ChargingHistState(), history, ends, types)

        assertEquals(ChargingSessionTexts("12345", "Stopped", "AC", "100", "21", "300"), state.sessions[0])
        assertEquals(ChargingSessionTexts(), state.sessions[1])
        assertEquals("5000", state.totalKwh)
        assertEquals("-", state.regenKwh)
        assertEquals("10", state.fullCharges)
        assertEquals("", state.partialCharges)
    }

    @Test
    fun noValueOrOutsideTheList_showsThreeDashes() {
        val history = ChargingHistory(
            sessions = listOf(ChargingSession(Double.NaN, Double.NaN, 5.0, Double.NaN)) + List(9) { ChargingSession() },
        )

        val state = ChargingHistViewModel.next(ChargingHistState(), history, ends, types)

        assertEquals(ChargingSessionTexts("", "---", "---", "", "-", "-"), state.sessions[0])
    }

    @Test
    fun theStateFollowsTheUseCase() = runTest {
        val obd = FakeObdRepository()
        obd.emit(mapOf(Sid.Counter_Full to 3.0))
        val viewModel = ChargingHistViewModel(ObserveChargingHistoryUseCase(obd) { Car.ZOE_R90 }, ends, types)

        val state = viewModel.state.first { it.fullCharges != "-" }

        assertEquals("3", state.fullCharges)
    }
}
