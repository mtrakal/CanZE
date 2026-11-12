package lu.fisch.canze.ui.prediction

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

/** The modern charging prediction in light, dark, Material You, before the first value and when not charging. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernPredictionScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val charging = PredictionState(
        rows = List(PredictionState.ROWS) {
            PredictionTableRow(PredictionViewModel.formatTime((it + 1) * 900), "${45 + 5 * it}", "${140 + 16 * it}", "${21.5 - it}")
        },
        batteryTemperature = "18°C",
        acPower = "22 kW",
        stateOfCharge = "45%",
    )

    private val notCharging = PredictionState(
        rows = List(PredictionState.ROWS) { PredictionTableRow(time = PredictionViewModel.NO_TIME) },
        batteryTemperature = "16°C",
        acPower = PredictionViewModel.NOT_CHARGING,
        stateOfCharge = "62%",
    )

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: PredictionState = charging) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_prediction),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernPredictionScreen(state, debugText = "#Debug")
                }
            }
        }

    @Test
    fun light() {
        shot("PredictionModern")
        compose.onNodeWithText("22 kW").assertIsDisplayed()
    }

    @Test
    fun dark() = shot("PredictionModern_dark", dark = true)

    @Test
    fun dynamic() = shot("PredictionModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() = shot("PredictionModern_nodata", state = PredictionState())

    @Test
    fun notCharging() = shot("PredictionModern_notcharging", state = notCharging)
}
