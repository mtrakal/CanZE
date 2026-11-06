package lu.fisch.canze.ui.braking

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
import lu.fisch.canze.domain.braking.BrakingTorques
import lu.fisch.canze.domain.braking.ObserveBrakingUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class BrakingViewModelTest :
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

        should("show the layout defaults before the first value") {
            val state = BrakingViewModel(ObserveBrakingUseCase(FakeObdRepository())).state.value

            state shouldBe BrakingState()
            state.maxBrakeProgress shouldBe 20
            state.request.text shouldBe null
        }

        should("follow the values") {
            runTest {
                val obd = FakeObdRepository().apply {
                    emit(
                        mapOf(
                            ObserveBrakingUseCase.TOTAL_POTENTIAL_RESISTIVE_WHEELS_TORQUE to -900.0,
                            ObserveBrakingUseCase.FRICTION_TORQUE to 100.4,
                            ObserveBrakingUseCase.ELEC_BRAKE_TORQUE to 650.6,
                        ),
                    )
                }

                val state = BrakingViewModel(ObserveBrakingUseCase(obd)).state.first { it != BrakingState() }

                state.request shouldBe TorqueBar(751, "751")
                state.electrical shouldBe TorqueBar(650, "651")
                state.friction shouldBe TorqueBar(100, "100")
                state.maxBrakeProgress shouldBe 900
            }
        }

        should("compute the bars as BrakingActivity") {
            // no values: NaN texts, empty bars (as the baseline screenshot)
            val empty = BrakingViewModel.stateOf(BrakingTorques())
            empty.request shouldBe TorqueBar(0, "NaN")
            empty.maxBrakeProgress shouldBe 0
            // an implausible potential torque shows the layout's 20
            BrakingViewModel.stateOf(BrakingTorques(potentialResistive = -2047.0)).maxBrakeProgress shouldBe 20
            BrakingViewModel.stateOf(BrakingTorques(potentialResistive = -2046.0)).maxBrakeProgress shouldBe 2046
        }
    })
