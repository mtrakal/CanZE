package lu.fisch.canze.domain.charging

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObserveChargingGraphUseCaseTest {
    private val obd = FakeObdRepository()

    @Test
    fun mapsTheFieldsToTheValues() = runBlocking {
        obd.emit(
            mapOf(
                ObserveChargingGraphUseCase.PILOT_CURRENT to 32.0,
                ObserveChargingGraphUseCase.CHARGING_POWER to 21.5,
                ObserveChargingGraphUseCase.MAX_CHARGING_POWER to 40.0,
                ObserveChargingGraphUseCase.AVAILABLE_ENERGY to 12.3,
                ObserveChargingGraphUseCase.BATTERY_TEMPERATURE to 18.0,
            ),
        )

        val values = ObserveChargingGraphUseCase(obd)().first()

        assertEquals(32.0, values.pilotCurrent, 0.0)
        assertEquals(21.5, values.chargingPower, 0.0)
        assertEquals(40.0, values.maxChargingPower, 0.0)
        assertTrue("no value yet", values.dcChargingPower.isNaN())
        assertEquals(12.3, values.availableEnergy, 0.0)
        assertEquals(18.0, values.batteryTemperature, 0.0)
    }

    @Test
    fun pollsAtTheIntervalsOfTheLayout() = runBlocking {
        obd.emit(emptyMap())

        ObserveChargingGraphUseCase(obd)().first()

        // the graphs at 10 s, the temperature (no interval in the layout) at the frame rate
        assertEquals(listOf(ObserveChargingGraphUseCase.SLOW_FIELDS, listOf("42e.44")), obd.observed)
        assertEquals(listOf(10_000, 0), obd.intervals)
    }
}
