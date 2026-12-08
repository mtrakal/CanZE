package lu.fisch.canze.ui.climatech

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.clima.ClimaPlotValues
import lu.fisch.canze.domain.clima.ClimaTechValues
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.TABLET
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

/** The modern climate screen of a ZOE in light, dark, Material You and before the first value, and of a Spring. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernClimaTechScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val lists = ClimaStatusLists(
        cooling = listOf("No request", "Cooling"),
        conditioning = listOf("None", "Heating"),
        climate = listOf("Idle", "AC mode"),
    )

    /** 10 minutes: the compressor starts after 2 minutes and the cabin cools from 30 to 22 °C. */
    private val sample: ClimaTechState = (0..20).fold(
        ClimaTechViewModel.reduce(ClimaTechState(Car.ZOE_R90), ClimaTechValues.Hvac(2400.0, 1.8, 1.0, 4.5, 12.3, 1.0, 1.0), lists),
    ) { state, i ->
        val on = i >= 4
        val values = ClimaPlotValues(
            compressorPower = if (on) 2500.0 - i * 60 else 0.0,
            compressorState = if (on) 1.0 else 2.0,
            external = 28.0,
            internal = if (on) 30.0 - (i - 4) * 0.5 else 30.0,
            setpoint = 22.0,
            battery = 24.0 + i * 0.1,
        )
        state.copy(plots = state.plots.next(values, i * 30_000L))
    }

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: ClimaTechState = sample) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_clima_tech),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernClimaTechScreen(state, debugText = "764.6143.110")
                }
            }
        }

    @Test
    fun light() {
        shot("ClimaTechModern")
        compose.onNodeWithText("Cooling").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.clima_legend_compressor_power)).assertIsDisplayed()
    }

    @Test
    fun dark() = shot("ClimaTechModern_dark", dark = true)

    @Test
    fun dynamic() = shot("ClimaTechModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() = shot("ClimaTechModern_nodata", state = ClimaTechState(Car.ZOE_R90))

    /** Plan 4 (AD.4): the tiles in four columns. */
    @Test
    @Config(qualifiers = TABLET)
    fun tablet() = shot("ClimaTechModern_tablet")

    @Test
    fun spring() {
        shot("ClimaTechModern_spring", state = ClimaTechState(Car.SPRING))
        compose.onNodeWithText(context.getString(R.string.clima_legend_compressor_power)).assertDoesNotExist()
    }
}
