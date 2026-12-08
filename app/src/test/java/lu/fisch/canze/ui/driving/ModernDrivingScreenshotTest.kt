package lu.fisch.canze.ui.driving

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.driving.DrivingValues
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The modern driving screen (portrait) in light, dark, Material You, the eco states, miles and a
 * 2x font. At the phone size it must fit without scrolling; the 2x font scrolls to the last card.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernDrivingScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private fun shot(
        name: String,
        dark: Boolean = false,
        dynamicScheme: ColorScheme? = null,
        eco: DrivingEco = DrivingEco(EcoState.ECO, smoothedKw = 11.0, instantKw = 12.0, dynamics = 0f),
        miles: Boolean = false,
        fontScale: Float = 1f,
    ) = compose.screenshot(name, dark, dynamicScheme) {
        val state = DrivingViewModel.stateOf(sample, destinationOdometer = 12_060f, tripStart = TripStart(11_900f, 20f, 3f), milesMode = miles)
        ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_driving),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    actions = { ModernDrivingMenu(onIntent = {}, onOpenHud = {}) },
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernDrivingScreen(state, eco, onIntent = {}, debugText = "7ec.623203.24 ... fail")
                }
            }
        }
    }

    @Test
    fun light() = shot("DrivingModern")

    @Test
    fun dark() = shot("DrivingModern_dark", dark = true)

    @Test
    fun dynamic() = shot("DrivingModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun regen() = shot("DrivingModern_regen", eco = DrivingEco(EcoState.REGEN, smoothedKw = -4.0, instantKw = -35.0, dynamics = 0f))

    @Test
    fun high() = shot("DrivingModern_high", eco = DrivingEco(EcoState.HIGH, smoothedKw = 40.0, instantKw = 45.0, dynamics = 2f))

    @Test
    fun miles() = shot("DrivingModern_miles", miles = true)

    @Test
    fun fontScale2() {
        shot("DrivingModern_fontscale2", fontScale = 2f)
        assertTrue("the 2x font must scroll", maxScroll() > 0f)
        compose.onNodeWithText(context.getString(R.string.label_TripEnergy)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun fitsWithoutScrollAtPhoneSize() {
        shot("DrivingModern_fit")
        assertTrue("the content must not scroll at the phone size", maxScroll() == 0f)
    }

    @Test
    fun showsTheTenValues() {
        shot("DrivingModern_values")
        listOf(
            R.string.label_pedal,
            R.string.label_wheel_torque,
            R.string.label_InstantConsumption,
            R.string.label_UserSOC,
            R.string.label_DistToDest,
            R.string.label_DistAvailAtDest,
            R.string.label_TripConsumption,
            R.string.label_TripDistance,
            R.string.label_TripEnergy,
        ).forEach { compose.onNodeWithText(context.getString(it)).assertIsDisplayed() }
        // the tenth value: the speed, with no label of its own
        compose.onNodeWithText("80").assertIsDisplayed()
    }

    private fun maxScroll(): Float = compose.onNodeWithTag(SCROLL_TAG).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].maxValue()

    private companion object {
        val sample = DrivingValues(
            dcPowerOut = 12.0,
            pedal = 40.0,
            totalPositiveTorque = 700.0,
            totalNegativeTorque = 0.0,
            totalPotentialResistiveWheelsTorque = -600.0,
            realSpeed = 80.0,
            stateOfCharge = 64.5,
            rangeEstimate = 150.0,
            odometer = 12_000.0,
            tripMeterB = 120.0,
            tripEnergyB = 18.0,
        )
    }
}

private const val SCROLL_TAG = "drivingScroll"
