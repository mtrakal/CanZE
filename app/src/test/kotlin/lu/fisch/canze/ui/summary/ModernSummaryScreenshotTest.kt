package lu.fisch.canze.ui.summary

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.summary.SummaryItem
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

/** The modern summary screen in light, dark, Material You and before the first value. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernSummaryScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = SummaryState(
        listOf(
            SummaryRow(SummaryItem.USER_SOC, "64.5"),
            SummaryRow(SummaryItem.REAL_SOC, "68.0"),
            SummaryRow(SummaryItem.HV_SOC, "66.2"),
            SummaryRow(SummaryItem.AVAILABLE_ENERGY, "26.4"),
            SummaryRow(SummaryItem.RANGE, "152.0 km"),
            SummaryRow(SummaryItem.STATE_OF_HEALTH, "93.0"),
            SummaryRow(SummaryItem.HV_TEMPERATURE, "21.5"),
            SummaryRow(SummaryItem.SPEED, "88.0 km/h"),
            SummaryRow(SummaryItem.DC_POWER, "14.2 kW"),
            SummaryRow(SummaryItem.TRIP_DISTANCE, "42.6 km"),
            SummaryRow(SummaryItem.TRIP_ENERGY, "6.3 kWh"),
            SummaryRow(SummaryItem.TRIP_CONSUMPTION, "14.8 kWh/100 km"),
            SummaryRow(SummaryItem.ODOMETER, "23456 km"),
            SummaryRow(SummaryItem.OUTSIDE_TEMPERATURE, "12.0"),
        ),
    )

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: SummaryState = sample) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_summary),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernSummaryScreen(state, debugText = "#Debug")
                }
            }
        }

    @Test
    fun light() {
        shot("SummaryModern")
        compose.onNodeWithText("152.0 km").assertIsDisplayed()
    }

    @Test
    fun dark() = shot("SummaryModern_dark", dark = true)

    @Test
    fun dynamic() = shot("SummaryModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() = shot("SummaryModern_nodata", state = SummaryState(sample.rows.map { SummaryRow(it.item) }))
}
