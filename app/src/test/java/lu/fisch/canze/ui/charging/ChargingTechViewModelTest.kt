package lu.fisch.canze.ui.charging

import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.charging.ChargingTechValues
import lu.fisch.canze.domain.charging.EvseValues
import lu.fisch.canze.domain.charging.ObserveChargingTechUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChargingTechViewModelTest {
    private val obd = FakeObdRepository()
    private val lists = ChargingTechLists(
        plugStatus = listOf("Not connected", "Connected"),
        mainsCurrentType = listOf("Nok", "AC mono"),
        supervisorState = listOf("Init", "Wait"),
        completionStatus = listOf("Init", "Done"),
        evseStatus = listOf("S0", "S1"),
        limitReached = listOf("No", "Yes"),
    )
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

    private val start = ChargingTechState(Car.ZOE_R90)

    @Test
    fun noValuesYet_asTheBaseline() {
        // every polled field updated with NaN, as on a car that does not answer (the XML screenshot)
        val nan = Double.NaN
        val values = ChargingTechValues(
            plugConnected = nan, acPilot = nan, availableChargingPower = nan, userSoc = nan, realSoc = nan, maxCharge = nan,
            availableEnergy = nan, batteryCurrent = nan, batteryVoltage = nan, stateOfHealth = nan, hvKilometers = nan,
            rangeEstimate = nan, compartmentTemperatures = List(12) { nan }, balancingBytes = List(12) { nan },
            mainsCurrentType = nan, phaseCurrents = List(3) { nan }, mainsActivePower = nan, groundResistance = nan,
            supervisorState = nan, completionStatus = nan,
        )

        val state = ChargingTechViewModel.next(start, values, lists)

        assertEquals("Not connected", state.plug)
        assertEquals("NaN", state.maxPilot)
        assertEquals("", state.availableChargingPower)
        assertEquals("", state.userSoc)
        assertEquals("-", state.energyToFull)
        assertEquals("NaN", state.dcPower)
        assertEquals("", state.current)
        assertEquals("NaN", state.stateOfHealth)
        assertEquals("NaN", state.range)
        assertEquals("NaN", state.compartmentTemperatures[0])
        assertEquals("00", state.balancing[11])
        assertEquals("Nok", state.mainsCurrentType)
        assertEquals("", state.phaseCurrents[2])
        assertEquals(listOf("-", "-", "-"), state.phaseVoltages)
        assertEquals("Init", state.supervisorState)
        assertEquals("Init", state.completionStatus)
    }

    @Test
    fun formatsAsTheActivity() {
        val values = ChargingTechValues(
            plugConnected = 1.0, acPilot = 16.4, availableChargingPower = 11.04, userSoc = 80.0, availableEnergy = 40.0,
            batteryVoltage = 400.0, batteryCurrent = -25.0, stateOfHealth = 95.6, rangeEstimate = 250.4,
            compartmentTemperatures = List(12) { 15.0 }, balancingBytes = List(12) { 10.0 },
            evse = EvseValues(status = 1.0, maxPower = 50.0, powerLimitReached = 1.0),
        )

        val state = ChargingTechViewModel.next(start, values, lists)

        assertEquals("Connected", state.plug)
        assertEquals("16", state.maxPilot)
        assertEquals("11.0", state.availableChargingPower)
        assertEquals("80.0", state.userSoc)
        assertEquals("40.0", state.availableEnergy)
        // 40 kWh at 80 %: 10 kWh to full
        assertEquals("10.0", state.energyToFull)
        assertEquals("-10.0", state.dcPower)
        assertEquals("-25.0", state.current)
        assertEquals("96", state.stateOfHealth)
        assertEquals("250", state.range)
        assertEquals(" 15", state.compartmentTemperatures[3])
        assertEquals("0A", state.balancing[3])
        assertEquals("S1", state.evse.status)
        assertEquals("50.0", state.evse.maxPower)
        assertEquals("Yes", state.evse.powerLimitReached)
    }

    @Test
    fun specialValues() {
        val state = ChargingTechViewModel.next(
            start,
            ChargingTechValues(availableChargingPower = 45.5, rangeEstimate = 1023.0, plugConnected = 7.0, userSoc = 0.0, availableEnergy = 3.0),
            lists,
        )

        assertEquals("-", state.availableChargingPower)
        assertEquals("---", state.range)
        // outside the list: the text stays
        assertEquals("-", state.plug)
        // no usable state of charge: energy to full stays
        assertEquals("-", state.energyToFull)
    }

    @Test
    fun aValueNotPolledKeepsTheText() {
        val first = ChargingTechViewModel.next(start, ChargingTechValues(realSoc = 50.0), lists)

        val second = ChargingTechViewModel.next(first, ChargingTechValues(), lists)

        assertEquals("50.0", second.realSoc)
    }

    @Test
    fun theStateFollowsTheUseCase() = runTest {
        obd.emit(mapOf(Sid.RealSoC to 55.0))
        val useCase = ObserveChargingTechUseCase(obd, { Car.ZOE_PH2 }, { false }) { _, _ -> }
        val viewModel = ChargingTechViewModel(useCase, Car.ZOE_PH2, lists)

        val state = viewModel.state.first { it.realSoc != "-" }

        assertEquals("55.0", state.realSoc)
        assertEquals(true, state.showEvse)
    }
}
