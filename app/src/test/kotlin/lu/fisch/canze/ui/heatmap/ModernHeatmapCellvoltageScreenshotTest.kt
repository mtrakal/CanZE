package lu.fisch.canze.ui.heatmap

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.heatmap.CellVoltages
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The modern voltage heatmap (a ZOE, 96 cells) with cell 21 selected, in light, dark and Material You; and the tap behaviour. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernHeatmapCellvoltageScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = HeatmapCellvoltageViewModel.next(
        HeatmapCellvoltageState(Car.ZOE_R90),
        CellVoltages(List(96) { 3.85 + (it * 7 % 19) * 0.001 }, List(96) { it == 20 }),
    )

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, selected: Int? = 20) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_heatmap_cellvoltage),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernHeatmapCellvoltageScreen(sample.copy(selected = selected), onSelect = {}, debugText = "7ec.623204.24 ... fail")
                }
            }
        }

    @Test
    fun light() = shot("HeatmapCellvoltageModern")

    @Test
    fun dark() = shot("HeatmapCellvoltageModern_dark", dark = true)

    @Test
    fun dynamic() = shot("HeatmapCellvoltageModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noSelection() {
        shot("HeatmapCellvoltageModern_none", selected = null)
        compose.onNodeWithText(context.getString(R.string.heatmap_cell_hint)).assertIsDisplayed()
    }

    @Test
    fun tapShowsSwitchesAndHidesTheCard() {
        val title = { n: Int -> context.getString(R.string.heatmap_cell_title, n) }
        compose.setContent {
            ModernTheme {
                var selected by remember { mutableStateOf<Int?>(null) }
                ModernHeatmapCellvoltageScreen(
                    sample.copy(selected = selected),
                    onSelect = { selected = HeatmapCellvoltageViewModel.toggle(selected, it) },
                    debugText = "",
                )
            }
        }
        compose.onNodeWithTag(cellTag(20)).performClick().assertIsSelected()
        compose.onNodeWithText(title(21)).assertIsDisplayed()
        compose.onNodeWithTag(cellTag(5)).performClick()
        compose.onNodeWithText(title(6)).assertIsDisplayed()
        compose.onNodeWithText(title(21)).assertDoesNotExist()
        compose.onNodeWithTag(cellTag(5)).performClick()
        compose.onNodeWithText(title(6)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.heatmap_cell_hint)).assertIsDisplayed()
    }
}
