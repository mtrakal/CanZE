package lu.fisch.canze.domain.braking

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.ObdRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObserveBrakingUseCaseTest {
    private val obd = FakeObdRepository()

    @Test
    fun mapsTheTorques() = runBlocking {
        obd.emit(
            mapOf(
                ObserveBrakingUseCase.TOTAL_POTENTIAL_RESISTIVE_WHEELS_TORQUE to -800.0,
                ObserveBrakingUseCase.FRICTION_TORQUE to 120.0,
            ),
        )

        val torques = ObserveBrakingUseCase(obd)().first()

        assertEquals(-800.0, torques.potentialResistive, 0.0)
        assertEquals(120.0, torques.friction, 0.0)
        assertTrue("no value yet", torques.electrical.isNaN())
    }

    @Test
    fun pollsTheFieldsOfTheBrakingScreenAsOftenAsTheyCome() = runBlocking {
        obd.emit(emptyMap())

        ObserveBrakingUseCase(obd)().first()

        assertEquals(listOf(listOf("1f8.16", "800.6101.24", "800.610a.24")), obd.observed)
        assertEquals(listOf(ObdRepository.INTERVAL_FRAME_RATE), obd.intervals)
    }
}
