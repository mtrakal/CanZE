package lu.fisch.canze.ui.heatmap

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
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

/** The modern temperature heatmap (12 compartments) in light, dark and Material You, and without data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernHeatmapBatcompScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = HeatmapBatcompViewModel.cells(listOf(15.0, 16.0, 17.0, 15.0, 14.0, 15.0, 16.0, 15.0, 15.0, 13.0, 15.0, 19.0))

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: HeatmapBatcompState = sample) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_heatmap_bat),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernHeatmapBatcompScreen(state, debugText = "130.44 ... fail")
                }
            }
        }

    @Test
    fun light() {
        shot("HeatmapBatcompModern")
        // every compartment is numbered: the 12th and its temperature
        compose.onNodeWithText("12").assertIsDisplayed()
        compose.onNodeWithText("19").assertIsDisplayed()
    }

    @Test
    fun dark() = shot("HeatmapBatcompModern_dark", dark = true)

    @Test
    fun dynamic() = shot("HeatmapBatcompModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() = shot("HeatmapBatcompModern_nodata", state = HeatmapBatcompViewModel.cells(List(12) { Double.NaN }))
}
