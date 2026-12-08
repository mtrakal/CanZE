package lu.fisch.canze.ui.charging

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The modern charging screen in light, dark, Material You, with the max charge alarm and without data; it fits a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernChargingScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = ChargingState(
        availableChargingPower = "22.0",
        maxCharge = "38.5",
        dcPower = "21.6",
        range = "168",
        userSoc = "64.0",
        realSoc = "68.0",
        stateOfHealth = "91.0",
        hvTemperature = "27.5",
        dcPowerKw = 21.6,
        userSocPercent = 64.0,
        // 25 minutes of charging, every 30 s, ramping up to 21.6 kW
        powerHistory = (0..50).map { PowerSample(it * 30_000L, minOf(21.6, it * 1.5)) },
    )

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: ChargingState = sample) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_charging),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernChargingScreen(state, debugText = "7ec.623203.24 ... fail")
                }
            }
        }

    @Test
    fun light() = shot("ChargingModern")

    @Test
    fun dark() = shot("ChargingModern_dark", dark = true)

    @Test
    fun dynamic() = shot("ChargingModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun alarm() = shot("ChargingModern_alarm", state = sample.copy(availableChargingPower = "22.0", maxCharge = "11.5", maxChargeAlarm = true))

    @Test
    fun noData() = shot("ChargingModern_nodata", state = ChargingState())

    @Test
    fun fitsWithoutScrollAtPhoneSize() {
        shot("ChargingModern_fit")
        val range = compose.onNodeWithTag(CHARGING_SCROLL_TAG).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("the content must not scroll at the phone size", range.maxValue() == 0f)
        compose.onNodeWithText(context.getString(R.string.label_SOH)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.charging_power_plot)).assertIsDisplayed()
    }

    @Test
    fun powerAxisGrowsPastThirtyKw() {
        assertEquals(listOf(0.0, 10.0, 20.0, 30.0), powerTicks(0.0))
        assertEquals(listOf(0.0, 10.0, 20.0, 30.0), powerTicks(21.6))
        assertEquals(listOf(0.0, 20.0, 40.0, 60.0), powerTicks(46.0))
    }
}
