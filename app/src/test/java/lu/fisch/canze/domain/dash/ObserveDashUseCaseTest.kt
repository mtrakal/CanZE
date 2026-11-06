package lu.fisch.canze.domain.dash

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObserveDashUseCaseTest {
    private val obd = FakeObdRepository()

    @Test
    fun mapsTheFieldsToTheValues() = runBlocking {
        obd.emit(
            mapOf(
                ObserveDashUseCase.POSITIVE_TORQUE to 210.0,
                ObserveDashUseCase.NEGATIVE_TORQUE to 30.0,
                ObserveDashUseCase.POTENTIAL_RESISTIVE_TORQUE to -800.0,
                ObserveDashUseCase.SPEED to 50.0,
            ),
        )

        val values = ObserveDashUseCase(obd)().first()

        assertEquals(210.0, values.positiveTorque, 0.0)
        assertEquals(30.0, values.negativeTorque, 0.0)
        assertEquals(-800.0, values.potentialResistiveTorque, 0.0)
        assertEquals(50.0, values.speed, 0.0)
        assertTrue("no value yet", values.power.isNaN())
    }

    @Test
    fun pollsAtTheIntervalsOfTheActivity() = runBlocking {
        obd.emit(emptyMap())

        ObserveDashUseCase(obd)().first()

        // the potential resistive torque every 7.2 s, the torques and the tachos at the frame rate
        assertEquals(listOf(listOf("1f8.16"), listOf("800.610b.24", "800.610c.24"), ObserveDashUseCase.TACHOS), obd.observed)
        assertEquals(listOf(7_200, 0, 0), obd.intervals)
    }
}
