package lu.fisch.canze.domain.driving

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ObserveDrivingUseCaseTest {
    private val obd = FakeObdRepository()

    @Test
    fun mapsTheFieldValues() = runBlocking {
        obd.emit(
            mapOf(
                ObserveDrivingUseCase.REAL_SPEED to 87.5,
                ObserveDrivingUseCase.DC_POWER_OUT to 14.0,
                ObserveDrivingUseCase.SOC to 64.0,
                ObserveDrivingUseCase.EVC_ODOMETER to 12345.0,
                ObserveDrivingUseCase.TRIP_ENERGY_B to 3.2,
            ),
        )

        val values = ObserveDrivingUseCase(obd)().first()

        assertEquals(87.5, values.realSpeed!!, 0.0)
        assertEquals(14.0, values.dcPowerOut!!, 0.0)
        assertEquals(64.0, values.stateOfCharge!!, 0.0)
        assertEquals(12345.0, values.odometer!!, 0.0)
        assertEquals(3.2, values.tripEnergyB!!, 0.0)
        assertNull("no value yet", values.tripMeterB)
    }

    @Test
    fun pollsAtTheIntervalsOfTheDrivingScreen() = runBlocking {
        obd.emit(emptyMap())

        ObserveDrivingUseCase(obd)().first()

        assertEquals(
            listOf(
                listOf("800.6109.24", "186.40", "800.610b.24", "800.610c.24", "1f8.16", "5d7.0"),
                listOf("42e.0", "654.42"),
                listOf("7ec.622006.24", "7ec.6233de.24", "7ec.6233dd.24"),
            ),
            obd.observed,
        )
        assertEquals(listOf(0, 7_200, 6_000), obd.intervals)
    }
}
