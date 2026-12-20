package lu.fisch.canze.ui.charging

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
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
import lu.fisch.canze.domain.charging.ChargingStatus
import lu.fisch.canze.domain.charging.ObserveChargingUseCase
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class ChargingViewModelTest :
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

        context("the texts") {
            should("show NaN without values, as the baseline") {
                val nan = Double.NaN

                val state = ChargingViewModel.next(ChargingState(), ChargingStatus(nan, nan, nan, nan, nan, nan, nan, nan))

                state shouldBe ChargingState("NaN", "NaN", false, "NaN", "NaN", "NaN", "NaN", "NaN", "NaN")
            }

            should("be formatted as the activity") {
                val status = ChargingStatus(
                    maxCharge = 30.04,
                    availableChargingPower = 22.0,
                    dcPower = 21.55,
                    rangeEstimate = 180.4,
                    userSoc = 54.0,
                    realSoc = 56.5,
                    stateOfHealth = 96.0,
                    hvTemperature = 18.0,
                )

                ChargingViewModel.next(ChargingState(), status) shouldBe
                    ChargingState("22.0", "30.0", false, "21.6", "180", "54.0", "56.5", "96.0", "18.0", dcPowerKw = 21.55, userSocPercent = 54.0)
            }

            should("show three dashes without charger or range estimate") {
                val state = ChargingViewModel.next(ChargingState(), ChargingStatus(availableChargingPower = 45.5, rangeEstimate = 1023.0))

                state.availableChargingPower shouldBe "---"
                state.range shouldBe "---"
                state.maxCharge shouldBe "-"
            }
        }

        context("the max charge alarm") {
            should("be on when the battery takes less than 80 % of the offered power") {
                ChargingViewModel.next(ChargingState(), ChargingStatus(maxCharge = 17.0, availableChargingPower = 22.0)).maxChargeAlarm shouldBe true
                ChargingViewModel.next(ChargingState(), ChargingStatus(maxCharge = 18.0, availableChargingPower = 22.0)).maxChargeAlarm shouldBe false
            }

            should("be off without a charger") {
                ChargingViewModel.next(ChargingState(), ChargingStatus(maxCharge = 10.0, availableChargingPower = 46.0)).maxChargeAlarm shouldBe false
                ChargingViewModel.next(ChargingState(), ChargingStatus(maxCharge = 10.0)).maxChargeAlarm shouldBe false
            }

            should("stay as it was when no max charge came") {
                ChargingViewModel.next(ChargingState(maxChargeAlarm = true), ChargingStatus(availableChargingPower = 46.0)).maxChargeAlarm shouldBe true
            }
        }

        context("the power history") {
            should("add a point per second at most, keeping the time of the merged point") {
                val one = ChargingViewModel.history(emptyList(), 11.0, now = 1_000)
                val merged = ChargingViewModel.history(one, 11.5, now = 1_500)
                val two = ChargingViewModel.history(merged, 12.0, now = 2_000)

                merged shouldBe listOf(PowerSample(1_000, 11.5))
                two shouldBe listOf(PowerSample(1_000, 11.5), PowerSample(2_000, 12.0))
            }

            should("skip missing values and drop points older than 40 minutes") {
                val start = listOf(PowerSample(0, 10.0), PowerSample(60_000, 11.0))
                val later = ChargingViewModel.HISTORY_MS + 30_000

                ChargingViewModel.history(start, Double.NaN, now = 120_000) shouldBe start
                ChargingViewModel.history(start, null, now = 120_000) shouldBe start
                ChargingViewModel.history(start, 12.0, now = later) shouldBe listOf(PowerSample(60_000, 11.0), PowerSample(later, 12.0))
            }

            should("keep the last DC power and usable SOC as numbers and tell when it charges") {
                val first = ChargingViewModel.next(ChargingState(), ChargingStatus(dcPower = 21.6, userSoc = 64.0))
                val second = ChargingViewModel.next(first, ChargingStatus(hvTemperature = 20.0))

                second.dcPowerKw shouldBe 21.6
                second.userSocPercent shouldBe 64.0
                second.charging shouldBe true
                ChargingState(dcPowerKw = 0.2).charging shouldBe false
                ChargingState().charging shouldBe false
            }

            should("collect the history on the ViewModel clock") {
                runTest {
                    var now = 5_000L
                    val obd = FakeObdRepository().apply { emit(mapOf(Sid.DcPowerIn to 21.0)) }
                    val viewModel =
                        ChargingViewModel(
                            ObserveChargingUseCase(obd) {
                                Car.SPRING
                            },
                            clock = { now },
                            dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                        )

                    viewModel.state.first { it.powerHistory.isNotEmpty() }.powerHistory shouldBe listOf(PowerSample(5_000, 21.0))
                    now = 7_000
                    obd.emit(mapOf(Sid.DcPowerIn to 22.0))
                    viewModel.state.first { it.powerHistory.size == 2 }.powerHistory.last() shouldBe PowerSample(7_000, 22.0)
                }
            }
        }

        should("follow the use case") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf(Sid.HvTemp to 21.0)) }
                val viewModel = ChargingViewModel(ObserveChargingUseCase(obd) { Car.SPRING }, dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()))

                viewModel.state.first { it.hvTemperature != "-" }.hvTemperature shouldBe "21.0"
            }
        }
    })
