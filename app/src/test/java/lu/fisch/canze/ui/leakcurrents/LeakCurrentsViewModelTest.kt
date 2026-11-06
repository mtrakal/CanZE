package lu.fisch.canze.ui.leakcurrents

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.leakcurrents.ObserveLeakCurrentsUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LeakCurrentsViewModelTest {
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
        obd.emit(mapOf(ObserveLeakCurrentsUseCase.HIGH_FREQUENCY to 250.0))

        val state = LeakCurrentsViewModel(ObserveLeakCurrentsUseCase(obd)).state.first { it.currents != null }

        assertEquals(250.0, state.currents!!.highFrequency, 0.0)
    }
}
