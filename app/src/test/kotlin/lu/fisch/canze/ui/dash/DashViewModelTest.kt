package lu.fisch.canze.ui.dash

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.dash.ObserveDashUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class DashViewModelTest :
    ShouldSpec({
        beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
        afterTest { Dispatchers.resetMain() }

        should("show the torques as integers on the bars") {
            runTest {
                val obd = FakeObdRepository().apply {
                    emit(mapOf(ObserveDashUseCase.POSITIVE_TORQUE to 210.7, ObserveDashUseCase.NEGATIVE_TORQUE to 30.2))
                }

                val state = DashViewModel(ObserveDashUseCase(obd)).state.first { it.values != null }

                state.accelTorque shouldBe 210
                state.brakeTorque shouldBe 30
            }
        }

        should("leave the bars empty without values, as NaN.toInt() did in DashActivity") {
            runTest {
                val obd = FakeObdRepository().apply { emit(emptyMap()) }

                val state = DashViewModel(ObserveDashUseCase(obd)).state.first { it.values != null }

                state.accelTorque shouldBe 0
                state.brakeTorque shouldBe 0
            }
        }
    })
