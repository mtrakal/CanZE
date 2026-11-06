package lu.fisch.canze.ui.charginggraph

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChargingGraphViewModelTest {
    private val obd = FakeObdRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun theStateFollowsTheValues() = runTest {
        obd.emit(mapOf(ObserveChargingGraphUseCase.PILOT_CURRENT to 16.0))

        val state = ChargingGraphViewModel(ObserveChargingGraphUseCase(obd)).state.first { it.values != null }

        assertEquals(16.0, state.values!!.pilotCurrent, 0.0)
    }
}
