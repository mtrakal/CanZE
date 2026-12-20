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
import lu.fisch.canze.domain.consumption.ConsumptionPlotValues
import lu.fisch.canze.domain.consumption.ConsumptionValues
import lu.fisch.canze.domain.consumption.ObserveConsumptionPlotsUseCase
import lu.fisch.canze.domain.consumption.ObserveConsumptionUseCase
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.StoredHistory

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

                    val state = ConsumptionViewModel(
                        ObserveConsumptionUseCase(obd),
                        Car.SPRING,
                        milesMode = false,
                        dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                    )
                        .state.first { it.values != null }

                    state.instantConsumption shouldBe InstantConsumptionText.PerDistance(9, "kWh/100km")
                    state.showRangePlot shouldBe true
                }
            }

            should("collect the plot lines on the ViewModel clock with the plot use case") {
                runTest {
                    var now = 5_000L
                    val obd = FakeObdRepository().apply {
                        emit(mapOf(ObserveConsumptionPlotsUseCase.POWER to 12.0, ObserveConsumptionPlotsUseCase.SOC to 70.0))
                    }
                    val viewModel = ConsumptionViewModel(
                        ObserveConsumptionUseCase(obd),
                        Car.ZOE_R90,
                        milesMode = false,
                        observePlots = ObserveConsumptionPlotsUseCase(obd),
                        clock = { now },
                        dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                    )

                    val first = viewModel.state.first { it.plots.power.isNotEmpty() }.plots
                    first.power shouldBe listOf(5_000L to 12.0)
                    first.soc shouldBe listOf(5_000L to 70.0)
                    first.speed shouldBe emptyList()
                    now = 7_000
                    obd.emit(mapOf(ObserveConsumptionPlotsUseCase.POWER to -4.0))
                    viewModel.state.first { it.plots.power.size == 2 }.plots.nowMs shouldBe 7_000
                }
            }

            should("start the plots with the stored history of the last hour, before the live points") {
                runTest {
                    val now = 4 * 60 * 60_000L
                    val stored = StoredHistory { sid ->
                        if (sid == ObserveConsumptionPlotsUseCase.SPEED) {
                            // too old, two within a second (one kept), one in the hour
                            listOf(now - 2 * 60 * 60_000L to 10.0, now - 50 * 60_000L to 30.0, now - 50 * 60_000L + 500 to 31.0, now - 60_000L to 80.0)
                        } else {
                            emptyList()
                        }
                    }
                    val obd = FakeObdRepository().apply { emit(mapOf(ObserveConsumptionPlotsUseCase.SPEED to 90.0)) }
                    val viewModel = ConsumptionViewModel(
                        ObserveConsumptionUseCase(obd),
                        Car.ZOE_R90,
                        milesMode = false,
                        observePlots = ObserveConsumptionPlotsUseCase(obd),
                        clock = { now },
                        history = stored,
                        dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher(testScheduler)),
                    )

                    val speed = viewModel.state.first { it.plots.speed.size == 3 }.plots.speed

                    speed shouldBe listOf(now - 50 * 60_000L to 31.0, now - 60_000L to 80.0, now to 90.0)
                }
            }

            should("keep the plots empty without the plot use case (the classic widgets poll themselves)") {
                runTest {
                    val obd = FakeObdRepository().apply {
                        emit(mapOf(ObserveConsumptionUseCase.INSTANT_CONSUMPTION to 9.0, ObserveConsumptionPlotsUseCase.POWER to 12.0))
                    }
                    ConsumptionViewModel(
                        ObserveConsumptionUseCase(obd),
                        Car.SPRING,
                        milesMode = false,
                        dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                    )
                        .state.first { it.values != null }.plots shouldBe ConsumptionPlots()
                }
            }

            should("drop plot points older than 10 minutes") {
                val old = ConsumptionPlots().next(ConsumptionPlotValues(power = 1.0), now = 0)
                val later = old.next(ConsumptionPlotValues(power = 2.0), now = ConsumptionViewModel.PLOT_WINDOW_MS + 1)

                later.power shouldBe listOf(ConsumptionViewModel.PLOT_WINDOW_MS + 1 to 2.0)
            }

            should("use the axes of the classic plots") {
                val km = ConsumptionAxes.of(Car.ZOE_Q210, milesMode = false)
                km.power.ticks shouldBe listOf(-30.0, 0.0, 30.0, 60.0)
                km.speed.max shouldBe 160.0
                km.rangeDelta.ticks shouldBe listOf(-12.0, -6.0, 0.0, 6.0, 12.0)
                km.range.max shouldBe 180.0
                ConsumptionAxes.of(Car.ZOE_R90, milesMode = false).range.max shouldBe 320.0
                val mi = ConsumptionAxes.of(Car.ZOE_R90, milesMode = true)
                mi.speed.max shouldBe 100.0
                mi.consumption.max shouldBe 64.0
                mi.range.max shouldBe 200.0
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
