package lu.fisch.canze.ui.leakcurrents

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

/** The modern leak currents screen in light, dark, Material You and before the first value. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernLeakCurrentsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    // 8 minutes of charging, a value every 15 s
    private val sample = LeakCurrentsState(
        dc = (0..32).map { it * 15_000L to 1.2 + (it % 4) * 0.2 },
        lowFrequency = (0..32).map { it * 15_000L to 3.0 + (it % 5) * 0.5 },
        highFrequency = (0..32).map { it * 15_000L to 220.0 + (it % 6) * 15 },
        extraHighFrequency = (0..32).map { it * 15_000L to 80.0 + (it % 3) * 10 },
        nowMs = 32 * 15_000L,
    )

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: LeakCurrentsState = sample) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_leakCurrents),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernLeakCurrentsScreen(state, debugText = "793.625057.24 ... fail")
                }
            }
        }

    @Test
    fun light() {
        shot("LeakCurrentsModern")
        compose.onNodeWithText("1.2").assertIsDisplayed()
    }

    @Test
    fun dark() = shot("LeakCurrentsModern_dark", dark = true)

    @Test
    fun dynamic() = shot("LeakCurrentsModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() = shot("LeakCurrentsModern_nodata", state = LeakCurrentsState())
}
