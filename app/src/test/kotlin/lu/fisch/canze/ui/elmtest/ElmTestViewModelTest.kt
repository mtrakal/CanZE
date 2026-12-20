package lu.fisch.canze.ui.elmtest

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifyOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.R
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.elmtest.DongleTestPort
import lu.fisch.canze.domain.elmtest.DongleTestStep
import lu.fisch.canze.domain.elmtest.TestDongleUseCase
import lu.fisch.canze.domain.logging.NoOpLogger
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class ElmTestViewModelTest :
    ShouldSpec({
        val dispatcher = UnconfinedTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        val text: (Int) -> String = { id -> "<$id>" }

        should("run the test when the screen opens and restart the poller when it goes") {
            val port: DongleTestPort = mockk(relaxed = true) {
                every { hasDevice() } returns true
                every { isConnected } returns false
            }
            val store = ViewModelStore()
            val viewModel = ViewModelProvider.create(
                store,
                viewModelFactory {
                    initializer {
                        ElmTestViewModel(
                            TestDongleUseCase(port, FakeObdRepository(), NoOpLogger),
                            text,
                            TestDispatcherProvider(dispatcher),
                            CoroutineScope(dispatcher),
                        )
                    }
                },
            )[ElmTestViewModel::class.java]

            viewModel.state.value.log shouldBe "<${R.string.message_PollerStopping}><${R.string.message_NoConnection}>"

            store.clear()
            verifyOrder {
                port.stopPoller()
                port.startPoller()
            }
        }

        should("print each step as ElmTestActivity") {
            fun text(step: DongleTestStep) = ElmTestViewModel.stepText(step) { id -> "<$id>" }

            text(DongleTestStep.DeviceMissing) shouldBe "\nDevice is null, initializing...\n"
            text(DongleTestStep.NoDevice) shouldBe "<${R.string.message_NoConnection}>\nDevice could not be initialized. Please check settings.\n"
            text(DongleTestStep.Connecting) shouldBe "<${R.string.message_Connecting}>\n"
            text(DongleTestStep.InitFailed("no answer")) shouldBe "<${R.string.message_InitFailed}><${R.string.message_Problem}>no answer\n"
            text(DongleTestStep.RequestFailed("-E-timeout")) shouldBe "-E-timeout\n"
            text(DongleTestStep.UnexpectedResult("61\r80")) shouldBe "<${R.string.message_UnexpectedResult}>61•80]\n"
            text(DongleTestStep.DiagnosticsStarted) shouldBe "\n\nDongle diagnostics (raw answers):\n"
            text(DongleTestStep.DiagnosticsLine("ate0: OK\n")) shouldBe "ate0: OK\n"
            text(DongleTestStep.DiagnosticsDone) shouldBe "\nDiagnostics done.\n"
        }
    })
