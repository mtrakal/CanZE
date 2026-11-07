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
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class ChargingGraphViewModelTest :
    ShouldSpec({
        beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
        afterTest { Dispatchers.resetMain() }

        should("follow the values") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf(ObserveChargingGraphUseCase.PILOT_CURRENT to 16.0)) }

                val state = ChargingGraphViewModel(ObserveChargingGraphUseCase(obd)).state.first { it.values != null }

                state.values?.pilotCurrent shouldBe 16.0
            }
        }
    })
