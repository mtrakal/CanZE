package lu.fisch.canze.domain.charging

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObserveChargingTechUseCaseTest {
    private val obd = FakeObdRepository()
    private val resolutions = mutableListOf<Pair<String, Double>>()

    private fun useCase(car: Car, altFields: Boolean = false) =
        ObserveChargingTechUseCase(obd, { car }, { altFields }) { sid, resolution -> resolutions += sid to resolution }

    @Test
    fun pollsAtTheIntervalsOfTheActivity() = runBlocking {
        obd.emit(emptyMap())

        useCase(Car.ZOE_R90)().first()

        // tester init once, battery 5 s, tester awake 1.5 s, charger at the frame rate
        assertEquals(listOf(-2, 5_000, 1_500, 0), obd.intervals)
        assertEquals(listOf(Sid.BcbTesterInit), obd.observed[0])
        assertEquals(12 + 24, obd.observed[1].size)
        assertEquals(listOf(Sid.BcbTesterAwake), obd.observed[2])
    }

    @Test
    fun theChargerFieldsDependOnTheCar() {
        val zoe = ObserveChargingTechUseCase.chargerSids(Car.ZOE_R240)
        assertTrue(zoe.containsAll(ObserveChargingTechUseCase.PHASE_VOLTAGES + ObserveChargingTechUseCase.INTER_PHASE_VOLTAGES))
        assertFalse(zoe.any { it in ObserveChargingTechUseCase.EVSE_SIDS })

        val ph2 = ObserveChargingTechUseCase.chargerSids(Car.ZOE_PH2)
        assertFalse(ph2.any { it in ObserveChargingTechUseCase.PHASE_VOLTAGES })
        assertTrue(ph2.containsAll(ObserveChargingTechUseCase.INTER_PHASE_VOLTAGES + ObserveChargingTechUseCase.EVSE_SIDS))

        val spring = ObserveChargingTechUseCase.chargerSids(Car.SPRING)
        assertFalse(spring.any { it in ObserveChargingTechUseCase.PHASE_VOLTAGES + ObserveChargingTechUseCase.INTER_PHASE_VOLTAGES })
        assertFalse(spring.any { it in ObserveChargingTechUseCase.EVSE_SIDS })
    }

    @Test
    fun mapsTheValues() = runBlocking {
        obd.emit(
            mapOf(
                Sid.PlugConnected to 1.0,
                Sid.UserSoC to 80.0,
                Sid.Preamble_CompartmentTemperatures + "296" to 21.0,
                Sid.Preamble_BalancingBytes + "104" to 255.0,
                Sid.Phase3CurrentRMS to 15.5,
                Sid.InterPhaseVoltage31 to 400.0,
            ),
        )

        val values = useCase(Car.ZOE_R90)().first()

        assertEquals(1.0, values.plugConnected!!, 0.0)
        assertEquals(80.0, values.userSoc!!, 0.0)
        assertEquals(21.0, values.compartmentTemperatures[11]!!, 0.0)
        assertEquals(255.0, values.balancingBytes[11]!!, 0.0)
        assertEquals(15.5, values.phaseCurrents[2]!!, 0.0)
        assertEquals(400.0, values.interPhaseVoltages[2]!!, 0.0)
        assertNull("not sent", values.realSoc)
        assertNull("not polled on this car", values.evse.status)
    }

    @Test
    fun theBcbVersionSetsThePilotResolution_inAltFieldsModeOnly() = runBlocking {
        obd.emit(mapOf(Sid.BcbVersion to 0x0700.toDouble()))
        val values = useCase(Car.ZOE_Q210, altFields = true)()
        val job = launch(Dispatchers.Unconfined) { values.collect { } }

        // the current value at the start is no update
        assertEquals(emptyList<Pair<String, Double>>(), resolutions)
        obd.emit(mapOf(Sid.BcbVersion to 0x0700.toDouble()))
        yield()
        obd.emit(mapOf(Sid.BcbVersion to 0x0900.toDouble()))
        yield()
        job.cancel()

        assertEquals(listOf(Sid.ACPilotDutyCycle to 1.0, Sid.ACPilotDutyCycle to 0.5), resolutions)
    }

    @Test
    fun withoutAltFieldsTheBcbVersionIsNotRead() = runBlocking {
        obd.emit(emptyMap())

        useCase(Car.ZOE_Q210)().first()

        assertFalse(obd.observed.any { Sid.BcbVersion in it })
    }
}
