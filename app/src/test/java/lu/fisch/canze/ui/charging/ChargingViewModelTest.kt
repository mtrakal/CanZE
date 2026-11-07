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
                    ChargingState("22.0", "30.0", false, "21.6", "180", "54.0", "56.5", "96.0", "18.0")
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

        should("follow the use case") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf(Sid.HvTemp to 21.0)) }
                val viewModel = ChargingViewModel(ObserveChargingUseCase(obd) { Car.SPRING })

                viewModel.state.first { it.hvTemperature != "-" }.hvTemperature shouldBe "21.0"
            }
        }
    })
