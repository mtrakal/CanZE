package lu.fisch.canze.ui.battery

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import lu.fisch.canze.R
import lu.fisch.canze.domain.battery.BatteryStatus
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.navigation.Screen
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

/** The modern battery screen (a ZOE) in light, dark, Material You and without data; it fits a phone without scrolling. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernBatteryScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = BatteryState(
        car = Car.ZOE_R90,
        serial = "Serial: 2B3C",
        status = BatteryStatus(
            stateOfHealth = 91.0,
            realStateOfCharge = 76.0,
            userStateOfCharge = 72.0,
            cellVoltages = List(96) { 3.842 + (it * 7 % 19) * 0.001 },
            moduleTemperatures = List(12) { 24.0 + it % 3 },
        ),
        // 20 minutes of history, every 30 s
        socHistory = (0..40).map { SocSample(it * 30_000L, 70.0 + it * 0.15, 66.0 + it * 0.15) },
    )

    private fun shot(
        name: String,
        dark: Boolean = false,
        dynamicScheme: ColorScheme? = null,
        state: BatteryState = sample,
        onOpen: (Screen) -> Unit = {},
    ) = compose.screenshot(name, dark, dynamicScheme) {
        ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
            val scheme = MaterialTheme.colorScheme
            ConnectionScaffold(
                context.getString(R.string.title_activity_battery),
                ConnectionState.CONNECTED,
                onBack = {},
                onBluetoothClick = {},
                containerColor = scheme.surface,
                appBarColor = scheme.surface,
                onAppBarColor = scheme.onSurface,
            ) {
                ModernBatteryScreen(state, onIntent = {}, onOpen = onOpen, debugText = "7bb.6161.96 ... fail")
            }
        }
    }

    @Test
    fun light() = shot("BatteryModern")

    @Test
    fun dark() = shot("BatteryModern_dark", dark = true)

    @Test
    fun dynamic() = shot("BatteryModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() = shot("BatteryModern_nodata", state = BatteryState(Car.ZOE_R90))

    @Test
    fun fitsWithoutScrollAtPhoneSize() {
        shot("BatteryModern_fit")
        val range = compose.onNodeWithTag(BATTERY_SCROLL_TAG).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("the content must not scroll at the phone size", range.maxValue() == 0f)
        compose.onNodeWithText("Serial: 2B3C").assertIsDisplayed()
    }

    @Test
    fun cardsOpenTheHeatmaps() {
        val opened = mutableListOf<Screen>()
        shot("BatteryModern_open", onOpen = { opened += it })
        compose.onNodeWithText(context.getString(R.string.graph_CellVoltages)).performClick()
        compose.onNodeWithText(context.getString(R.string.graph_ModuleTemperatures)).performClick()
        assertEquals(listOf(Screen.HeatmapCellvoltage, Screen.HeatmapBatcomp), opened)
    }
}
