package lu.fisch.canze.ui.driving

import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.driving.DrivingValues
import lu.fisch.canze.domain.driving.ObserveDrivingUseCase
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.obd.FakeObdRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DrivingViewModelTest {
    private val obd = FakeObdRepository()
    private val settings = FakeSettingsRepository()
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

    private fun viewModel(milesMode: Boolean = false) = DrivingViewModel(ObserveDrivingUseCase(obd), settings, milesMode)

    private fun state(values: DrivingValues, dest: Float = 0f, start: TripStart = TripStart(0f, 0f, 0f), miles: Boolean = false) =
        DrivingViewModel.stateOf(values, dest, start, miles)

    @Test
    fun beforeTheFirstValueTheLayoutDefaultsShow() {
        val state = viewModel().state.value

        assertEquals(DrivingState(), state)
        assertEquals(10, state.pedalProgress)
        assertEquals(10, state.maxBrakeProgress)
        assertEquals("-", state.speed)
        assertEquals(TripDisplay.NotYet, state.trip)
    }

    @Test
    fun withoutDataEverythingIsNaN_asTheBaseline() {
        val nan = Double.NaN
        val state = state(DrivingValues(nan, nan, nan, nan, nan, nan, nan, nan, nan, nan, nan))

        assertEquals("NaN", state.speed)
        assertEquals("-", state.consumption)
        assertEquals("-", state.distanceToDestination)
        assertEquals("-", state.distanceAvailableAtDestination)
        assertEquals(TripDisplay.Values("NaN", "NaN", "NaN"), state.trip)
        assertEquals("NaN", state.stateOfCharge)
        assertEquals(0, state.pedalProgress)
        assertEquals(0, state.maxBrakeProgress)
    }

    @Test
    fun barsAndTexts() {
        val state = state(
            DrivingValues(
                pedal = 63.0,
                totalNegativeTorque = 400.0,
                totalPositiveTorque = 900.0,
                totalPotentialResistiveWheelsTorque = -1200.0,
                realSpeed = 88.04,
                stateOfCharge = 55.25,
            ),
        )

        assertEquals(63, state.pedalProgress)
        assertEquals(400, state.brakeTorqueProgress)
        assertEquals(900, state.accelTorqueProgress)
        assertEquals(1200, state.maxBrakeProgress)
        assertEquals("88.0", state.speed)
        assertEquals("55.3", state.stateOfCharge)
        // an implausible potential torque shows 10
        assertEquals(10, state(DrivingValues(totalPotentialResistiveWheelsTorque = -2047.0)).maxBrakeProgress)
    }

    @Test
    fun consumption_asDrivingActivity() {
        assertEquals("20.0", DrivingViewModel.consumption(10.0, 50.0, milesMode = false))
        assertEquals("-", DrivingViewModel.consumption(10.0, 5.0, milesMode = false))
        assertEquals("3.00", DrivingViewModel.consumption(10.0, 30.0, milesMode = true))
        assertEquals("-", DrivingViewModel.consumption(0.0, 30.0, milesMode = true))
        // no speed yet counts as 0
        assertEquals("-", state(DrivingValues(dcPowerOut = 10.0)).consumption)
    }

    @Test
    fun distancesToDestination_asDrivingActivity() {
        assertEquals(60 to 90, DrivingViewModel.distancesToDestination(150.0, 1000f, 1060f))
        assertEquals(0 to 0, DrivingViewModel.distancesToDestination(150.0, 1000f, 990f))
        assertNull(DrivingViewModel.distancesToDestination(150.0, 1000f, 0f))
        assertNull(DrivingViewModel.distancesToDestination(0.0, 1000f, 1060f))
        assertNull(DrivingViewModel.distancesToDestination(150.0, Float.NaN, 1060f))
        assertNull(DrivingViewModel.distancesToDestination(null, 1000f, 1060f))

        val state = state(DrivingValues(rangeEstimate = 150.0, odometer = 1000.0), dest = 1060f)
        assertEquals("60", state.distanceToDestination)
        assertEquals("90", state.distanceAvailableAtDestination)
    }

    @Test
    fun trip_asDrivingActivity() {
        val start = TripStart(savedTripStart = 900f, startDistance = 10f, startEnergy = 2f)
        val values = DrivingValues(odometer = 1000.0, tripMeterB = 100.0, tripEnergyB = 17.0)

        assertEquals(TripDisplay.Values("16.7", "90.0", "15.0"), state(values, start = start).trip)
        assertEquals(TripDisplay.Values("6.0", "90.0", "15.0"), state(values, start = start, miles = true).trip)
        // trip meter B was reset on the dashboard after the start was saved
        assertEquals(TripDisplay.Reset, state(values.copy(tripMeterB = 50.0), start = start).trip)
        // nothing driven since the start
        assertEquals(TripDisplay.Waiting, state(values.copy(tripMeterB = 10.0, odometer = 910.0), start = start).trip)
        // only one of both trip values so far
        assertEquals(TripDisplay.Waiting, state(DrivingValues(odometer = 1000.0, tripEnergyB = 17.0), start = TripStart(1000f, 0f, 0f)).trip)
    }

    @Test
    fun theDistanceDialogNeedsAnOdometer() = runTest {
        val viewModel = viewModel()
        val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

        viewModel.onIntent(DrivingIntent.SetDistanceToDestination)
        assertFalse(viewModel.state.value.distanceDialog)

        obd.emit(mapOf(ObserveDrivingUseCase.EVC_ODOMETER to 1000.0, ObserveDrivingUseCase.RANGE_ESTIMATE to 150.0))
        viewModel.onIntent(DrivingIntent.SetDistanceToDestination)
        assertTrue(viewModel.state.value.distanceDialog)

        viewModel.onIntent(DrivingIntent.DistanceEntered("25", double = false))
        assertFalse(viewModel.state.value.distanceDialog)
        assertEquals(1025f, settings.destinationOdometer)
        assertEquals("25", viewModel.state.value.distanceToDestination)
        assertEquals("125", viewModel.state.value.distanceAvailableAtDestination)

        viewModel.onIntent(DrivingIntent.DistanceEntered("25", double = true))
        assertEquals(1050f, settings.destinationOdometer)

        viewModel.onIntent(DrivingIntent.SetDistanceToDestination)
        viewModel.onIntent(DrivingIntent.DistanceEntered("abc", double = false))
        assertFalse(viewModel.state.value.distanceDialog)
        assertEquals(1050f, settings.destinationOdometer)
        collecting.cancel()
    }

    @Test
    fun resetTripConsumptionStoresTheStart() = runTest {
        val viewModel = viewModel()
        val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

        // no trip values yet: nothing happens
        viewModel.onIntent(DrivingIntent.ResetTripConsumption)
        assertEquals(TripStart(0f, 0f, 0f), settings.tripStart)

        obd.emit(
            mapOf(
                ObserveDrivingUseCase.EVC_ODOMETER to 1000.0,
                ObserveDrivingUseCase.TRIP_METER_B to 120.0,
                ObserveDrivingUseCase.TRIP_ENERGY_B to 20.0,
            ),
        )
        viewModel.state.first { it.trip != TripDisplay.NotYet }
        viewModel.onIntent(DrivingIntent.ResetTripConsumption)

        assertEquals(TripStart(880f, 120f, 20f), settings.tripStart)
        assertEquals(TripDisplay.Waiting, viewModel.state.value.trip)
        collecting.cancel()
    }

    @Test
    fun theStoredValuesAreUsed() = runTest {
        settings.destinationOdometer = 1100f
        val viewModel = viewModel(milesMode = true)
        obd.emit(mapOf(ObserveDrivingUseCase.EVC_ODOMETER to 1000.0, ObserveDrivingUseCase.RANGE_ESTIMATE to 150.0))

        val state = viewModel.state.first { it.distanceToDestination != "-" }

        assertEquals("100", state.distanceToDestination)
        assertEquals("50", state.distanceAvailableAtDestination)
        assertTrue(state.milesMode)
    }
}
