package lu.fisch.canze.ui.auxbatt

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

/** The modern 12 V battery screen in light, dark, Material You and before the first value. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernAuxBattScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = AuxBattState(
        voltage = "14.1",
        current = "3.1",
        dcDcLoad = "40.0",
        vehicleState = "Driving",
        voltageUnderLoad = "13.9",
        currentUnderLoad = "2.8",
        auxStatus = "No replacement needed",
        // 20 minutes: parked at 12.6 V, then driving with the DC-DC converter at 14.1 V
        voltageHistory = (0..40).map { it * 30_000L to if (it < 10) 12.6 else 14.1 },
        stateHistory = (0..40).map { it * 30_000L to if (it < 10) 1.0 else 4.0 },
        nowMs = 40 * 30_000L,
    )

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: AuxBattState = sample) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_auxbatt),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernAuxBattScreen(state, debugText = "7ec.622005.24 ... fail")
                }
            }
        }

    @Test
    fun light() {
        shot("AuxBattModern")
        compose.onNodeWithText("No replacement needed").assertIsDisplayed()
    }

    @Test
    fun dark() = shot("AuxBattModern_dark", dark = true)

    @Test
    fun dynamic() = shot("AuxBattModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() = shot("AuxBattModern_nodata", state = AuxBattState())
}
