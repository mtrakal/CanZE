package lu.fisch.canze.ui.braking

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import lu.fisch.canze.R
import lu.fisch.canze.domain.braking.BrakingTorques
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

/** The modern braking screen in light, dark, Material You and before the first value. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernBrakingScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = BrakingViewModel.stateOf(BrakingTorques(potentialResistive = -900.0, friction = 150.0, electrical = 600.0))

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: BrakingState = sample) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_braking),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernBrakingScreen(state, debugText = "1f8.28 ... fail")
                }
            }
        }

    @Test
    fun light() {
        shot("BrakingModern")
        compose.onNodeWithText("750 Nm").assertIsDisplayed()
        compose.onNodeWithText("150 Nm").assertIsDisplayed()
    }

    @Test
    fun dark() = shot("BrakingModern_dark", dark = true)

    @Test
    fun dynamic() = shot("BrakingModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() {
        shot("BrakingModern_nodata", state = BrakingState())
        compose.onNodeWithText(context.getString(R.string.label_diff_friction_torque)).assertIsDisplayed()
    }
}
