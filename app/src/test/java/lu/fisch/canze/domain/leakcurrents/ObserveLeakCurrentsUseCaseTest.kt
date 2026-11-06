package lu.fisch.canze.domain.leakcurrents

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObserveLeakCurrentsUseCaseTest {
    private val obd = FakeObdRepository()

    @Test
    fun mapsTheFieldsToTheCurrents() = runBlocking {
        obd.emit(mapOf(ObserveLeakCurrentsUseCase.DC to 1.5, ObserveLeakCurrentsUseCase.EXTRA_HIGH_FREQUENCY to 120.0))

        val currents = ObserveLeakCurrentsUseCase(obd)().first()

        assertEquals(1.5, currents.dc, 0.0)
        assertTrue("no value yet", currents.lowFrequency.isNaN())
        assertTrue("no value yet", currents.highFrequency.isNaN())
        assertEquals(120.0, currents.extraHighFrequency, 0.0)
    }

    @Test
    fun keepsTheChargerAwakeAsTheActivityDid() = runBlocking {
        obd.emit(emptyMap())

        ObserveLeakCurrentsUseCase(obd)().first()

        // tester session once, tester present every 1.5 s, the currents at the frame rate
        assertEquals(listOf(listOf("793.50c0.0"), listOf("793.7e01.0"), ObserveLeakCurrentsUseCase.CURRENTS), obd.observed)
        assertEquals(listOf(-2, 1_500, 0), obd.intervals)
    }
}
