package lu.fisch.canze.domain.battery

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObserveBatteryUseCaseTest {
    private val obd = FakeObdRepository()

    @Test
    fun mapsTheFieldValuesToTheBatteryStatus() = runBlocking {
        val cells = ObserveBatteryUseCase.cellVoltageSids(Car.ZOE_R90)
        obd.emit(
            mapOf(
                ObserveBatteryUseCase.STATE_OF_HEALTH to 94.0,
                ObserveBatteryUseCase.REAL_SOC to 81.5,
                ObserveBatteryUseCase.USER_SOC to 80.0,
                cells.first() to 3.91,
                cells.last() to 3.89,
                ObserveBatteryUseCase.MODULE_TEMPERATURES[11] to 17.0,
            ),
        )

        val status = ObserveBatteryUseCase(obd) { Car.ZOE_R90 }().first()

        assertEquals(94.0, status.stateOfHealth, 0.0)
        assertEquals(81.5, status.realStateOfCharge, 0.0)
        assertEquals(80.0, status.userStateOfCharge, 0.0)
        assertEquals(96, status.cellVoltages.size)
        assertEquals(3.91, status.cellVoltages.first(), 0.0)
        assertEquals(3.89, status.cellVoltages.last(), 0.0)
        assertTrue("no value yet", status.cellVoltages[1].isNaN())
        assertEquals(12, status.moduleTemperatures.size)
        assertEquals(17.0, status.moduleTemperatures[11], 0.0)
    }

    @Test
    fun aSpringHas72Cells() = runBlocking {
        obd.emit(emptyMap())

        val status = ObserveBatteryUseCase(obd) { Car.SPRING }().first()

        assertEquals(72, status.cellVoltages.size)
        assertEquals(3 + 72 + 12, obd.observed.single().size)
    }

    @Test
    fun cellSidsFollowTheFrameLayout() {
        val cells = ObserveBatteryUseCase.cellVoltageSids(Car.ZOE_PH2)

        assertEquals("7bb.6141.16", cells[0])
        assertEquals("7bb.6141.992", cells[61])
        assertEquals("7bb.6142.16", cells[62])
        assertEquals("7bb.6142.544", cells[95])
    }
}
