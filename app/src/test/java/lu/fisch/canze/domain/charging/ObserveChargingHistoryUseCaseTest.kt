package lu.fisch.canze.domain.charging

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ObserveChargingHistoryUseCaseTest {
    private val obd = FakeObdRepository()

    @Test
    fun theSessionsAreReadNewestFirst() = runBlocking {
        obd.emit(
            mapOf(
                Sid.Preamble_KM + "240" to 12_345.0,
                Sid.Preamble_END + "96" to 1.0,
                Sid.Preamble_TYP + "96" to 2.0,
                Sid.Preamble_SOC + "168" to 99.0,
                Sid.Preamble_TMP + "96" to 21.0,
                Sid.Preamble_DUR + "168" to 300.0,
                Sid.Preamble_KM + "24" to 1_000.0,
                Sid.Preamble_DUR + "24" to 60.0,
                Sid.Total_kWh to 5_000.0,
                Sid.Total_Spring_Regen_kWh to 400.0,
            ),
        )

        val history = ObserveChargingHistoryUseCase(obd) { Car.SPRING }().first()

        assertEquals(ChargingSession(12_345.0, 1.0, 2.0, 99.0, 21.0, 300.0), history.sessions[0])
        assertEquals(1_000.0, history.sessions[9].odometer!!, 0.0)
        assertEquals(60.0, history.sessions[9].duration!!, 0.0)
        assertEquals(5_000.0, history.totalKwh!!, 0.0)
        assertEquals(400.0, history.regenKwh!!, 0.0)
    }

    @Test
    fun allFieldsAtTheFrameRate() = runBlocking {
        obd.emit(emptyMap())

        ObserveChargingHistoryUseCase(obd) { Car.ZOE_PH2 }().first()

        assertEquals(listOf(0), obd.intervals)
        assertEquals(10 * 6 + 4, obd.observed.single().size)
        assertEquals(Sid.Total_Regen_kWh, obd.observed.single().last())
    }

    @Test
    fun aPhase1HasNoRegenField() = runBlocking {
        obd.emit(mapOf(Sid.Total_Regen_kWh to 1.0, Sid.Total_Spring_Regen_kWh to 2.0))

        val history = ObserveChargingHistoryUseCase(obd) { Car.ZOE_Q90 }().first()

        assertNull(history.regenKwh)
        assertFalse(obd.observed.single().contains(Sid.Total_Regen_kWh))
    }
}
