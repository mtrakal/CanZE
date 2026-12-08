package lu.fisch.canze.ui.heatmap

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.heatmap.CellVoltages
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

/** Compare with `docs/screenshots/xml/HeatmapCellvoltageActivity*.png` (a Spring, every cell NaN). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class HeatmapCellvoltageScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_heatmap_cellvoltage)

    private fun capture(name: String, darkTheme: Boolean) {
        val state = HeatmapCellvoltageViewModel.next(
            HeatmapCellvoltageState(Car.SPRING),
            CellVoltages(List(72) { Double.NaN }, List(72) { false }),
        )
        compose.screenshot(name, darkTheme) {
            ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
                HeatmapCellvoltageScreen(state, debugText = "7ec.623204.24 ... fail")
            }
        }
    }

    @Test
    fun light() = capture("HeatmapCellvoltageScreen", darkTheme = false)

    @Test
    fun dark() = capture("HeatmapCellvoltageScreen_dark", darkTheme = true)
}
