package lu.fisch.canze.ui.dtc

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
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

/** The modern DTC screen in light, dark and Material You; the buttons and the dropdown send intents. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernDtcScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = DtcState(
        ecus = listOf("AIRBAG", "TDB", "EVC", "LBC"),
        selected = 2,
        log = "\nQuery EVC (Electric Vehicle Controller)\n" +
            "Sending initialisation sequence\nReceived expected result\n\n" +
            "*** DTC 0A9464 (Battery charge too low) ***\n" +
            "Flags: Test failed, Confirmed DTC\n\n" +
            "*** DTC 0C1A00 (Charge plug lock) ***\n" +
            "Flags: Pending DTC\n",
    )

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, onIntent: (DtcIntent) -> Unit = {}) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_dtc),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernDtcScreen(sample, onIntent)
                }
            }
        }

    @Test
    fun light() {
        val intents = mutableListOf<DtcIntent>()
        shot("DtcModern", onIntent = { intents += it })

        compose.onNodeWithText(context.getString(R.string.button_QueryDTCs)).performClick()
        compose.onNodeWithText("EVC").performClick()
        compose.onNodeWithText("LBC").performClick()
        assertEquals(listOf(DtcIntent.Query, DtcIntent.SelectEcu(3)), intents)
    }

    @Test
    fun dark() = shot("DtcModern_dark", dark = true)

    @Test
    fun dynamic() = shot("DtcModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))
}
