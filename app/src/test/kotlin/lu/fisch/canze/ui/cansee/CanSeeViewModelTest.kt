package lu.fisch.canze.ui.cansee

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class CanSeeViewModelTest :
    ShouldSpec({
        beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
        afterTest { Dispatchers.resetMain() }

        should("start with WiFi off and empty fields, as the layout") {
            CanSeeViewModel().state.value shouldBe CanSeeState(CanSeeWifiMode.OFF, "", "", leds = false, serialDebugging = false)
        }

        should("keep what the user entered") {
            val viewModel = CanSeeViewModel()

            viewModel.onIntent(CanSeeIntent.SelectWifiMode(CanSeeWifiMode.ACCESS_POINT))
            viewModel.onIntent(CanSeeIntent.EditSsid("CanSee"))
            viewModel.onIntent(CanSeeIntent.EditPassword("secret"))
            viewModel.onIntent(CanSeeIntent.SetLeds(true))
            viewModel.onIntent(CanSeeIntent.SetSerialDebugging(true))

            viewModel.state.value shouldBe CanSeeState(CanSeeWifiMode.ACCESS_POINT, "CanSee", "secret", leds = true, serialDebugging = true)
        }

        should("close on back") {
            runTest {
                val viewModel = CanSeeViewModel()
                val effects = mutableListOf<CanSeeEffect>()
                val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects += it } }

                viewModel.onIntent(CanSeeIntent.Back)

                effects shouldBe listOf(CanSeeEffect.Close)
                collecting.cancel()
            }
        }
    })
