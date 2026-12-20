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
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.leakcurrents.LeakCurrents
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

                val state = LeakCurrentsViewModel(
                    ObserveLeakCurrentsUseCase(obd),
                    dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                ).state.first {
                    it.currents !=
                        null
                }

                state.currents?.highFrequency shouldBe 250.0
            }
        }

        should("collect the four currents on the ViewModel clock, skipping missing values") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf(ObserveLeakCurrentsUseCase.DC to 1.5)) }

                val state = LeakCurrentsViewModel(ObserveLeakCurrentsUseCase(obd), clock = {
                    4_000L
                }, dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher())).state.first { it.dc.isNotEmpty() }

                state.dc shouldBe listOf(4_000L to 1.5)
                state.highFrequency shouldBe emptyList()
                state.nowMs shouldBe 4_000
            }
        }

        should("drop points older than 10 minutes") {
            val currents = LeakCurrents(1.0, 2.0, 3.0, 4.0)
            val old = LeakCurrentsViewModel.next(LeakCurrentsState(), currents, now = 0)

            LeakCurrentsViewModel.next(old, currents, now = LeakCurrentsViewModel.HISTORY_MS + 1).extraHighFrequency shouldBe
                listOf(LeakCurrentsViewModel.HISTORY_MS + 1 to 4.0)
        }
    })
