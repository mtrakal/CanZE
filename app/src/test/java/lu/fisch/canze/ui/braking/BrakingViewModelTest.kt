package lu.fisch.canze.ui.braking

import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.braking.BrakingTorques
import lu.fisch.canze.domain.braking.ObserveBrakingUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BrakingViewModelTest {
    private val obd = FakeObdRepository()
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
    fun beforeTheFirstValueTheLayoutDefaultsShow() {
        val state = BrakingViewModel(ObserveBrakingUseCase(obd)).state.value

        assertEquals(BrakingState(), state)
        assertEquals(20, state.maxBrakeProgress)
        assertEquals(null, state.request.text)
    }

    @Test
    fun theStateFollowsTheValues() = runTest {
        obd.emit(
            mapOf(
                ObserveBrakingUseCase.TOTAL_POTENTIAL_RESISTIVE_WHEELS_TORQUE to -900.0,
                ObserveBrakingUseCase.FRICTION_TORQUE to 100.4,
                ObserveBrakingUseCase.ELEC_BRAKE_TORQUE to 650.6,
            ),
        )

        val state = BrakingViewModel(ObserveBrakingUseCase(obd)).state.first { it != BrakingState() }

        assertEquals(TorqueBar(751, "751"), state.request)
        assertEquals(TorqueBar(650, "651"), state.electrical)
        assertEquals(TorqueBar(100, "100"), state.friction)
        assertEquals(900, state.maxBrakeProgress)
    }

    @Test
    fun stateOf_asBrakingActivity() {
        // no values: NaN texts, empty bars (as the baseline screenshot)
        val empty = BrakingViewModel.stateOf(BrakingTorques())
        assertEquals(TorqueBar(0, "NaN"), empty.request)
        assertEquals(0, empty.maxBrakeProgress)
        // an implausible potential torque shows the layout's 20
        assertEquals(20, BrakingViewModel.stateOf(BrakingTorques(potentialResistive = -2047.0)).maxBrakeProgress)
        assertEquals(2046, BrakingViewModel.stateOf(BrakingTorques(potentialResistive = -2046.0)).maxBrakeProgress)
    }
}
