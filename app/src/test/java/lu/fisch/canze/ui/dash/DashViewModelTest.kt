package lu.fisch.canze.ui.dash

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.dash.ObserveDashUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashViewModelTest {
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
    fun theBarsShowTheTorquesAsIntegers() = runTest {
        obd.emit(mapOf(ObserveDashUseCase.POSITIVE_TORQUE to 210.7, ObserveDashUseCase.NEGATIVE_TORQUE to 30.2))

        val state = DashViewModel(ObserveDashUseCase(obd)).state.first { it.values != null }

        assertEquals(210, state.accelTorque)
        assertEquals(30, state.brakeTorque)
    }

    @Test
    fun noValueYet_theBarsAreEmpty() = runTest {
        obd.emit(emptyMap())

        val state = DashViewModel(ObserveDashUseCase(obd)).state.first { it.values != null }

        // NaN.toInt() is 0, as in DashActivity
        assertEquals(0, state.accelTorque)
        assertEquals(0, state.brakeTorque)
    }
}
