package lu.fisch.canze.ui.driving

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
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

@OptIn(ExperimentalCoroutinesApi::class)
class DrivingViewModelTest :
    ShouldSpec({
        val locale = Locale.getDefault()
        beforeTest {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            Locale.setDefault(Locale.US)
        }
        afterTest {
            Dispatchers.resetMain()
            Locale.setDefault(locale)
        }

        fun viewModel(obd: FakeObdRepository, settings: FakeSettingsRepository, milesMode: Boolean = false) =
            DrivingViewModel(ObserveDrivingUseCase(obd), settings, milesMode)

        fun state(values: DrivingValues, dest: Float = 0f, start: TripStart = TripStart(0f, 0f, 0f), miles: Boolean = false) =
            DrivingViewModel.stateOf(values, dest, start, miles)

        context("the state") {
            should("show the layout defaults before the first value") {
                val state = viewModel(FakeObdRepository(), FakeSettingsRepository()).state.value

                state shouldBe DrivingState()
                state.pedalProgress shouldBe 10
                state.maxBrakeProgress shouldBe 10
                state.speed shouldBe "-"
                state.trip shouldBe TripDisplay.NotYet
            }

            should("show the ECO badge only while the ECO button of the car is on") {
                state(DrivingValues(ecoMode = 1.0)).ecoMode shouldBe true
                state(DrivingValues(ecoMode = 0.0)).ecoMode shouldBe false
                state(DrivingValues(ecoMode = Double.NaN)).ecoMode shouldBe false
                // cars without the field (Spring) never show it
                state(DrivingValues()).ecoMode shouldBe false
            }

            should("show NaN without data, as the baseline") {
                val nan = Double.NaN
                val state = state(DrivingValues(nan, nan, nan, nan, nan, nan, nan, nan, nan, nan, nan))

                state.speed shouldBe "NaN"
                state.consumption shouldBe "-"
                state.distanceToDestination shouldBe "-"
                state.distanceAvailableAtDestination shouldBe "-"
                state.trip shouldBe TripDisplay.Values("NaN", "NaN", "NaN")
                state.stateOfCharge shouldBe "NaN"
                // the HUD bar rounds this one: NaN is no value
                state.stateOfChargeValue shouldBe null
                state.pedalProgress shouldBe 0
                state.maxBrakeProgress shouldBe 0
            }

            should("fill the bars and texts") {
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

                state.pedalProgress shouldBe 63
                state.brakeTorqueProgress shouldBe 400
                state.accelTorqueProgress shouldBe 900
                state.maxBrakeProgress shouldBe 1200
                state.speed shouldBe "88.0"
                state.stateOfCharge shouldBe "55.3"
                // an implausible potential torque shows 10
                state(DrivingValues(totalPotentialResistiveWheelsTorque = -2047.0)).maxBrakeProgress shouldBe 10
            }

            should("compute the consumption as DrivingActivity") {
                DrivingViewModel.consumption(10.0, 50.0, milesMode = false) shouldBe "20.0"
                DrivingViewModel.consumption(10.0, 5.0, milesMode = false) shouldBe "-"
                DrivingViewModel.consumption(10.0, 30.0, milesMode = true) shouldBe "3.00"
                DrivingViewModel.consumption(0.0, 30.0, milesMode = true) shouldBe "-"
                // no speed yet counts as 0
                state(DrivingValues(dcPowerOut = 10.0)).consumption shouldBe "-"
            }

            should("compute the distances to the destination as DrivingActivity") {
                DrivingViewModel.distancesToDestination(150.0, 1000f, 1060f) shouldBe (60 to 90)
                DrivingViewModel.distancesToDestination(150.0, 1000f, 990f) shouldBe (0 to 0)
                DrivingViewModel.distancesToDestination(150.0, 1000f, 0f) shouldBe null
                DrivingViewModel.distancesToDestination(0.0, 1000f, 1060f) shouldBe null
                DrivingViewModel.distancesToDestination(150.0, Float.NaN, 1060f) shouldBe null
                DrivingViewModel.distancesToDestination(null, 1000f, 1060f) shouldBe null

                val state = state(DrivingValues(rangeEstimate = 150.0, odometer = 1000.0), dest = 1060f)
                state.distanceToDestination shouldBe "60"
                state.distanceAvailableAtDestination shouldBe "90"
            }

            should("compute the trip as DrivingActivity") {
                val start = TripStart(savedTripStart = 900f, startDistance = 10f, startEnergy = 2f)
                val values = DrivingValues(odometer = 1000.0, tripMeterB = 100.0, tripEnergyB = 17.0)

                state(values, start = start).trip shouldBe TripDisplay.Values("16.7", "90.0", "15.0")
                state(values, start = start, miles = true).trip shouldBe TripDisplay.Values("6.0", "90.0", "15.0")
                // trip meter B was reset on the dashboard after the start was saved
                state(values.copy(tripMeterB = 50.0), start = start).trip shouldBe TripDisplay.Reset
                // nothing driven since the start
                state(values.copy(tripMeterB = 10.0, odometer = 910.0), start = start).trip shouldBe TripDisplay.Waiting
                // only one of both trip values so far
                state(DrivingValues(odometer = 1000.0, tripEnergyB = 17.0), start = TripStart(1000f, 0f, 0f)).trip shouldBe TripDisplay.Waiting
            }
        }

        context("the intents") {
            should("ask for the distance only with an odometer and store the destination") {
                runTest {
                    val obd = FakeObdRepository()
                    val settings = FakeSettingsRepository()
                    val viewModel = viewModel(obd, settings)
                    val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

                    viewModel.onIntent(DrivingIntent.SetDistanceToDestination)
                    viewModel.state.value.distanceDialog shouldBe false

                    obd.emit(mapOf(ObserveDrivingUseCase.EVC_ODOMETER to 1000.0, ObserveDrivingUseCase.RANGE_ESTIMATE to 150.0))
                    viewModel.onIntent(DrivingIntent.SetDistanceToDestination)
                    viewModel.state.value.distanceDialog shouldBe true

                    viewModel.onIntent(DrivingIntent.DistanceEntered("25", double = false))
                    viewModel.state.value.distanceDialog shouldBe false
                    settings.destinationOdometer shouldBe 1025f
                    viewModel.state.value.distanceToDestination shouldBe "25"
                    viewModel.state.value.distanceAvailableAtDestination shouldBe "125"

                    viewModel.onIntent(DrivingIntent.DistanceEntered("25", double = true))
                    settings.destinationOdometer shouldBe 1050f

                    viewModel.onIntent(DrivingIntent.SetDistanceToDestination)
                    viewModel.onIntent(DrivingIntent.DistanceEntered("abc", double = false))
                    viewModel.state.value.distanceDialog shouldBe false
                    settings.destinationOdometer shouldBe 1050f
                    collecting.cancel()
                }
            }

            should("store the trip start on a reset") {
                runTest {
                    val obd = FakeObdRepository()
                    val settings = FakeSettingsRepository()
                    val viewModel = viewModel(obd, settings)
                    val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

                    // no trip values yet: nothing happens
                    viewModel.onIntent(DrivingIntent.ResetTripConsumption)
                    settings.tripStart shouldBe TripStart(0f, 0f, 0f)

                    obd.emit(
                        mapOf(
                            ObserveDrivingUseCase.EVC_ODOMETER to 1000.0,
                            ObserveDrivingUseCase.TRIP_METER_B to 120.0,
                            ObserveDrivingUseCase.TRIP_ENERGY_B to 20.0,
                        ),
                    )
                    viewModel.state.first { it.trip != TripDisplay.NotYet }
                    viewModel.onIntent(DrivingIntent.ResetTripConsumption)

                    settings.tripStart shouldBe TripStart(880f, 120f, 20f)
                    viewModel.state.value.trip shouldBe TripDisplay.Waiting
                    collecting.cancel()
                }
            }

            should("use the stored destination") {
                runTest {
                    val obd = FakeObdRepository()
                    val viewModel = viewModel(obd, FakeSettingsRepository(destinationOdometer = 1100f), milesMode = true)
                    obd.emit(mapOf(ObserveDrivingUseCase.EVC_ODOMETER to 1000.0, ObserveDrivingUseCase.RANGE_ESTIMATE to 150.0))

                    val state = viewModel.state.first { it.distanceToDestination != "-" }

                    state.distanceToDestination shouldBe "100"
                    state.distanceAvailableAtDestination shouldBe "50"
                    state.milesMode shouldBe true
                }
            }

            should("keep the windshield mirror and store it in the settings") {
                runTest(UnconfinedTestDispatcher()) {
                    val settings = FakeSettingsRepository()
                    val viewModel = viewModel(FakeObdRepository(), settings)
                    backgroundScope.launch { viewModel.hudMirror.collect { } }

                    viewModel.hudMirror.value shouldBe false
                    viewModel.onIntent(DrivingIntent.SetHudMirror(true))

                    viewModel.hudMirror.value shouldBe true
                    settings.hudMirror shouldBe true

                    viewModel.onIntent(DrivingIntent.SetHudMirror(false))
                    settings.hudMirror shouldBe false
                }
            }

            should("show the stored mirror when another view model changed it before collection starts") {
                runTest(UnconfinedTestDispatcher()) {
                    val settings = FakeSettingsRepository()
                    val a = viewModel(FakeObdRepository(), settings)
                    val b = viewModel(FakeObdRepository(), settings)
                    b.hudMirror.value shouldBe false

                    a.onIntent(DrivingIntent.SetHudMirror(true))

                    // b starts to be collected only now (it came back to the foreground)
                    b.hudMirror.first { it } shouldBe true
                }
            }
        }
    })
