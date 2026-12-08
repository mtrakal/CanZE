package lu.fisch.canze.ui.firmware

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.firmware.FirmwareKind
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

/** The modern firmware screen in light, dark and Material You, and the Twizy test screen while the CSV is written. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernFirmwareScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = FirmwareState(
        FirmwareKind.FIRMWARE,
        ecus = listOf(
            "EVC (Electric Vehicle Controller)",
            "LBC (Lithium Battery Controller)",
            "BCB (Battery Charger Block)",
            "TDB (Instrument panel)",
            "UBP (Brake booster)",
        ),
        selected = 1,
        versions = listOf("LBC, diagVersion:0A", "LBC, supplier:CONTI", "LBC, soft:1234", "LBC, version:BEEF"),
    )

    private fun shot(
        name: String,
        dark: Boolean = false,
        dynamicScheme: ColorScheme? = null,
        state: FirmwareState = sample,
        onIntent: (FirmwareIntent) -> Unit = {},
    ) = compose.screenshot(name, dark, dynamicScheme) {
        ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
            val scheme = MaterialTheme.colorScheme
            ConnectionScaffold(
                context.getString(R.string.title_activity_firmware),
                ConnectionState.CONNECTED,
                onBack = {},
                onBluetoothClick = {},
                containerColor = scheme.surface,
                appBarColor = scheme.surface,
                onAppBarColor = scheme.onSurface,
            ) {
                ModernFirmwareScreen(state, onIntent, debugText = "7bb.6180")
            }
        }
    }

    @Test
    fun light() {
        val intents = mutableListOf<FirmwareIntent>()
        shot("FirmwareModern", onIntent = { intents += it })

        compose.onNodeWithText("TDB (Instrument panel)").performClick()
        compose.onNodeWithText(context.getString(R.string.button_WriteCsv)).performClick()
        assertEquals(listOf(FirmwareIntent.SelectEcu(3), FirmwareIntent.WriteAll), intents)
    }

    @Test
    fun dark() = shot("FirmwareModern_dark", dark = true)

    @Test
    fun dynamic() = shot("FirmwareModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun twizyDumping() {
        shot("FirmwareModern_twizy", state = FirmwareState(FirmwareKind.TWIZY, dumping = true))
        compose.onNodeWithText(context.getString(R.string.button_WriteCsv)).assertIsNotEnabled()
    }
}
