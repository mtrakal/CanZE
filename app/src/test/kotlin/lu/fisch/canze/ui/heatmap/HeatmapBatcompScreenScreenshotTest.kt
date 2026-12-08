package lu.fisch.canze.ui.heatmap

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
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

/** Compare with `docs/screenshots/xml/HeatmapBatcompActivity*.png` (no data: every compartment NaN). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class HeatmapBatcompScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_heatmap_bat)

    private fun capture(name: String, darkTheme: Boolean) {
        val state = HeatmapBatcompViewModel.cells(List(12) { Double.NaN })
        compose.screenshot(name, darkTheme) {
            ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
                HeatmapBatcompScreen(state, debugText = "130.44 ... fail")
            }
        }
    }

    @Test
    fun light() = capture("HeatmapBatcompScreen", darkTheme = false)

    @Test
    fun dark() = capture("HeatmapBatcompScreen_dark", darkTheme = true)
}
