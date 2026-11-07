package lu.fisch.canze.ui.elmtest

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.elmtest.DongleTestStep
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Compare with `docs/screenshots/xml/ElmTestActivity*.png`: the fake dongle answers NO DATA, the
 * ISO-TP request fails, the raw answers follow.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ElmTestScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun capture(name: String, darkTheme: Boolean) {
        val app = RuntimeEnvironment.getApplication()
        val steps = listOf(
            DongleTestStep.Initialising,
            DongleTestStep.Expected,
            DongleTestStep.IsoTpRequest,
            DongleTestStep.RequestFailed("-E-ISOTP rx error:NODATA"),
            DongleTestStep.DiagnosticsStarted,
        ) + DIAGNOSTICS.map { DongleTestStep.DiagnosticsLine("$it\n") } + DongleTestStep.DiagnosticsDone
        val log = steps.joinToString("") { ElmTestViewModel.stepText(it, app::getString) }
        compose.screenshot(name, darkTheme) {
            ConnectionScaffold(app.getString(R.string.title_activity_elm_test), ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
                ElmTestScreen(ElmTestState(log))
            }
        }
    }

    @Test
    fun light() = capture("ElmTestScreen", darkTheme = false)

    @Test
    fun dark() = capture("ElmTestScreen_dark", darkTheme = true)

    private companion object {
        /** The raw answers in the baseline. */
        val DIAGNOSTICS = listOf(
            "atz: ELM327<sp>v1.5", "ate0: OK", "atl0: OK", "ats1: OK", "ath1: OK", "ati: ELM327<sp>v1.5", "atrv: OK",
            "atsp6: OK", "atdp: OK", "atcs: OK", "--- bus traffic (atma 2000 ms)", "atma: OK<cr><cr>", "atcs: NO<sp>DATA",
            "--- EVC, CanZE way (atcaf0, custom flow control)", "atcaf0: OK", "atsh7e4: OK", "atcra7ec: OK", "atfcsh7e4: OK",
            "atfcsd300000: OK", "atfcsm1: OK", "03222003: NO<sp>DATA", "--- EVC, standard way (atcaf1)", "atfcsm0: OK",
            "atcaf1: OK", "222003: NO<sp>DATA", "--- standard way, no receive filter (any ECU)", "atar: OK", "222003: NO<sp>DATA",
            "atcs: OK", "--- init again: true",
        )
    }
}
