package lu.fisch.canze.ui.charginggraph

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class ChargingGraphViewModelTest :
    ShouldSpec({
        beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
        afterTest { Dispatchers.resetMain() }

        should("follow the values") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf(ObserveChargingGraphUseCase.PILOT_CURRENT to 16.0)) }

                val state = ChargingGraphViewModel(
                    ObserveChargingGraphUseCase(obd),
                    dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                ).state.first {
                    it.values !=
                        null
                }

                state.values?.pilotCurrent shouldBe 16.0
            }
        }

        should("keep the plot lines on the ViewModel clock and leave out values the car did not send") {
            runTest {
                var now = 1_000L
                val obd = FakeObdRepository().apply { emit(mapOf(ObserveChargingGraphUseCase.CHARGING_POWER to 11.0)) }
                val viewModel =
                    ChargingGraphViewModel(ObserveChargingGraphUseCase(obd), clock = { now }, dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()))

                val first = viewModel.state.first { it.plots.chargingPower.isNotEmpty() }.plots
                first.chargingPower shouldBe listOf(1_000L to 11.0)
                first.pilotCurrent shouldBe emptyList()
                now = 11_000
                obd.emit(mapOf(ObserveChargingGraphUseCase.CHARGING_POWER to 10.5))
                viewModel.state.first { it.plots.chargingPower.size == 2 }.plots.nowMs shouldBe 11_000
            }
        }
    })
