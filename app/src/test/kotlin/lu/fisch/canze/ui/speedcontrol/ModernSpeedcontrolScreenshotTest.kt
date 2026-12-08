package lu.fisch.canze.ui.speedcontrol

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The modern average speed screen in light, dark, Material You and before the start; a tap starts it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernSpeedcontrolScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = SpeedcontrolState(
        speed = "87",
        unit = " km/h",
        log = "2026-11-07 10:12:13: 92 km/h\n2026-11-07 10:31:40: 87 km/h",
        details = SpeedDetails.Message(R.string.message_gotsecond),
    )

    private fun shot(
        name: String,
        dark: Boolean = false,
        dynamicScheme: ColorScheme? = null,
        state: SpeedcontrolState = sample,
        onIntent: (SpeedcontrolIntent) -> Unit = {},
    ) = compose.screenshot(name, dark, dynamicScheme) {
        ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
            val scheme = MaterialTheme.colorScheme
            ConnectionScaffold(
                context.getString(R.string.title_activity_speedcontrol),
                ConnectionState.CONNECTED,
                onBack = {},
                onBluetoothClick = {},
                containerColor = scheme.surface,
                appBarColor = scheme.surface,
                onAppBarColor = scheme.onSurface,
            ) {
                ModernSpeedcontrolScreen(state, onIntent, debugText = "5d7.0 ... fail")
            }
        }
    }

    @Test
    fun light() = shot("SpeedcontrolModern")

    @Test
    fun dark() = shot("SpeedcontrolModern_dark", dark = true)

    @Test
    fun dynamic() = shot("SpeedcontrolModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun beforeTheStartATapStarts() {
        val intents = mutableListOf<SpeedcontrolIntent>()
        shot("SpeedcontrolModern_start", state = SpeedcontrolState(), onIntent = { intents += it })
        val hint = context.getString(R.string.label_TapToStart)
        compose.onNodeWithText(hint).assertIsDisplayed()
        compose.onNodeWithText(hint).performClick()
        assertEquals(listOf<SpeedcontrolIntent>(SpeedcontrolIntent.Start), intents)
    }
}
