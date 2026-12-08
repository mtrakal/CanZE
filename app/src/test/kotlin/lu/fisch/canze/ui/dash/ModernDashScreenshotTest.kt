package lu.fisch.canze.ui.dash

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.dash.DashValues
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

/** The modern dash in light, dark, Material You, while regenerating and before the first value. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernDashScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val driving = DashState(
        brakeTorque = 0,
        accelTorque = 700,
        values = DashValues(700.0, 0.0, -900.0, power = 24.0, rangeDelta = -3.5, speed = 92.0, consumption = 26.1),
    )

    private val regenerating = DashState(
        brakeTorque = 600,
        accelTorque = 0,
        values = DashValues(0.0, 600.0, -900.0, power = -18.0, rangeDelta = 4.0, speed = 61.0, consumption = -29.5),
    )

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: DashState = driving) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_dash),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernDashScreen(state)
                }
            }
        }

    @Test
    fun light() {
        shot("DashModern")
        compose.onNodeWithText("92.0").assertIsDisplayed()
        compose.onNodeWithText("700 Nm").assertIsDisplayed()
    }

    @Test
    fun dark() = shot("DashModern_dark", dark = true)

    @Test
    fun dynamic() = shot("DashModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun regen() = shot("DashModern_regen", state = regenerating)

    @Test
    fun noData() = shot("DashModern_nodata", state = DashState())
}
