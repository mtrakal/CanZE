package lu.fisch.canze.ui.leakcurrents

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.leakcurrents.ObserveLeakCurrentsUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class LeakCurrentsViewModelTest :
    ShouldSpec({
        beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
        afterTest { Dispatchers.resetMain() }

        should("follow the values") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf(ObserveLeakCurrentsUseCase.HIGH_FREQUENCY to 250.0)) }

                val state = LeakCurrentsViewModel(ObserveLeakCurrentsUseCase(obd)).state.first { it.currents != null }

                state.currents?.highFrequency shouldBe 250.0
            }
        }
    })
