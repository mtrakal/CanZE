package lu.fisch.canze.ui.consumption

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.consumption.ConsumptionValues
import lu.fisch.canze.domain.consumption.ObserveConsumptionUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class ConsumptionViewModelTest :
    ShouldSpec({
        beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
        afterTest { Dispatchers.resetMain() }

        val km = ConsumptionState(Car.ZOE_R90, milesMode = false)
        val miles = ConsumptionState(Car.ZOE_R90, milesMode = true)
        fun values(consumption: Double, positive: Double = 0.0, negative: Double = 0.0, potential: Double = 0.0) =
            ConsumptionValues(positive, negative, potential, consumption)

        context("the torque") {
            should("show accelerating minus braking torque") {
                val state = ConsumptionViewModel.reduce(km, values(Double.NaN, positive = 250.9, negative = 40.2))

                state.accelTorque shouldBe 250
                state.brakeTorque shouldBe 40
                state.wheelTorque shouldBe 210
            }

            should("show the potential resistive torque as positive, 10 above 2046") {
                ConsumptionViewModel.reduce(km, values(0.0, potential = -900.0)).maxBrakeTorque shouldBe 900
                ConsumptionViewModel.reduce(km, values(0.0, potential = -3000.0)).maxBrakeTorque shouldBe 10
            }

            should("show 0 Nm without values, as NaN.toInt() did") {
                ConsumptionViewModel.reduce(km, values(Double.NaN, Double.NaN, Double.NaN, Double.NaN)).wheelTorque shouldBe 0
            }
        }

        context("the instant consumption") {
            should("split it into the regeneration and the consumption bar") {
                val consuming = ConsumptionViewModel.reduce(km, values(17.8))
                consuming.consumptionPositive shouldBe 17
                consuming.consumptionNegative shouldBe 0
                consuming.instantConsumption shouldBe InstantConsumptionText.PerDistance(17, "kWh/100km")

                val regenerating = ConsumptionViewModel.reduce(km, values(-12.0))
                regenerating.consumptionPositive shouldBe 0
                regenerating.consumptionNegative shouldBe 12
            }

            should("keep the bars and show a dash without a value") {
                val before = ConsumptionViewModel.reduce(km, values(20.0))

                val state = ConsumptionViewModel.reduce(before, values(Double.NaN))

                state.consumptionPositive shouldBe 20
                state.instantConsumption shouldBe InstantConsumptionText.None
            }

            should("show miles per kWh in miles mode, a dash for 0") {
                ConsumptionViewModel.reduce(miles, values(25.0)).instantConsumption shouldBe InstantConsumptionText.DistancePerEnergy(4.0)
                ConsumptionViewModel.reduce(miles, values(0.0)).instantConsumption shouldBe InstantConsumptionText.None
            }
        }

        context("the screen") {
            should("follow the values") {
                runTest {
                    val obd = FakeObdRepository().apply { emit(mapOf(ObserveConsumptionUseCase.INSTANT_CONSUMPTION to 9.0)) }

                    val state = ConsumptionViewModel(ObserveConsumptionUseCase(obd), Car.SPRING, milesMode = false)
                        .state.first { it.values != null }

                    state.instantConsumption shouldBe InstantConsumptionText.PerDistance(9, "kWh/100km")
                    state.showRangePlot shouldBe true
                }
            }

            should("hide the range plot on a Ph2") {
                ConsumptionState(Car.ZOE_PH2, milesMode = false).showRangePlot shouldBe false
            }

            should("choose the layout as ConsumptionActivity") {
                ConsumptionLayout.of(1080, 2274, 2.625f, milesMode = false) shouldBe ConsumptionLayout.STANDARD
                ConsumptionLayout.of(1080, 2274, 2.625f, milesMode = true) shouldBe ConsumptionLayout.MILES
                // a 1280 × 400 car display
                ConsumptionLayout.of(1280, 400, 1f, milesMode = true) shouldBe ConsumptionLayout.DASH
                ConsumptionLayout.of(470, 2000, 1f, milesMode = false) shouldBe ConsumptionLayout.DASH
            }
        }
    })
