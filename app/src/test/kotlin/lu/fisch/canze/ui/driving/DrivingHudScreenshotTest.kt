package lu.fisch.canze.ui.driving

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import lu.fisch.canze.domain.driving.DrivingValues
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.LANDSCAPE
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The driving HUD (landscape, spec 3.1) in its states, in light, dark and Material You, and the
 * windshield mirror. Also the layout rules (the speed ends above the power line, the mirror shows
 * only its five values) and the toggle.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = LANDSCAPE)
@Suppress("TooManyFunctions")
class DrivingHudScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun shot(
        name: String,
        state: DrivingState = hudState(SAMPLE),
        eco: DrivingEco = ECO,
        mirrored: Boolean = false,
        dark: Boolean = false,
        dynamicScheme: ColorScheme? = null,
    ) = compose.screenshot(name, dark, dynamicScheme) {
        ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
            DrivingHudScreen(state, eco, mirrored, onMirrorChange = {}, onBack = {}, onBluetoothClick = {})
        }
    }

    @Test
    fun eco() = shot("DrivingHud_eco")

    @Test
    fun ecoDark() = shot("DrivingHud_eco_dark", dark = true)

    @Test
    fun ecoDynamic() = shot("DrivingHud_eco_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun regen() = shot(
        "DrivingHud_regen",
        state = hudState(values(realSpeed = 74.0, dcPowerKw = -35.0)),
        eco = DrivingEco(EcoState.REGEN, smoothedKw = -28.0, instantKw = -35.0),
    )

    @Test
    fun normal() = shot(
        "DrivingHud_normal",
        state = hudState(values(realSpeed = 110.0, dcPowerKw = 31.0)),
        eco = DrivingEco(EcoState.NORMAL, smoothedKw = 28.4, instantKw = 31.0),
    )

    @Test
    fun high() = shot(
        "DrivingHud_high",
        state = hudState(values(realSpeed = 128.0, dcPowerKw = 63.0)),
        eco = DrivingEco(EcoState.HIGH, smoothedKw = 52.0, instantKw = 63.0),
    )

    @Test
    fun neutral() = shot("DrivingHud_neutral", state = hudState(DrivingValues()), eco = DrivingEco())

    @Test
    fun mirror() = shot("DrivingHud_mirror", mirrored = true)

    @Test
    fun speedEndsAbovePowerLine() {
        setHud(mirrored = false, onMirrorChange = {})
        val speed = compose.onNodeWithTag(SPEED_TAG, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val line = compose.onNodeWithTag(POWER_LINE_TAG, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("the speed ($speed) must end above the power line ($line)", speed.bottom <= line.top)
    }

    @Test
    fun mirrorShowsOnlyItsFiveValues() {
        setHud(mirrored = true, onMirrorChange = {})
        listOf(SPEED_TAG, RING_TAG, POWER_LINE_TAG, SOC_TAG, RANGE_TAG).forEach { tag ->
            compose.onAllNodesWithTag(tag, useUnmergedTree = true).assertCountEquals(1)
        }
        compose.onAllNodesWithTag(SECONDARY_TAG, useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithTag(TOGGLE_TAG, useUnmergedTree = true).assertIsOn()
    }

    @Test
    fun toggleIsASwitchThatReportsItsNewValue() {
        var requested: Boolean? = null
        setHud(mirrored = false, onMirrorChange = { requested = it })
        compose.onNodeWithTag(TOGGLE_TAG, useUnmergedTree = true)
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .performClick()
        assertEquals(true, requested)
    }

    @Test
    fun toggleOfTheMirrorReportsOff() {
        var requested: Boolean? = null
        setHud(mirrored = true, onMirrorChange = { requested = it })
        compose.onNodeWithTag(TOGGLE_TAG, useUnmergedTree = true).assertIsOn().performClick()
        assertEquals(false, requested)
    }

    private fun setHud(mirrored: Boolean, onMirrorChange: (Boolean) -> Unit) {
        compose.setContent {
            CanzeTheme(darkTheme = false) {
                ModernTheme(darkTheme = false) {
                    DrivingHudScreen(hudState(SAMPLE), ECO, mirrored, onMirrorChange, onBack = {}, onBluetoothClick = {})
                }
            }
        }
    }

    private companion object {
        const val SPEED_TAG = "hudSpeed"
        const val RING_TAG = "hudRing"
        const val POWER_LINE_TAG = "powerLine"
        const val SOC_TAG = "hudSoc"
        const val RANGE_TAG = "hudRange"
        const val SECONDARY_TAG = "hudSecondary"
        const val TOGGLE_TAG = "hudMirrorToggle"

        val ECO = DrivingEco(EcoState.ECO, smoothedKw = 9.6, instantKw = 12.4)
        val SAMPLE = values(realSpeed = 90.0, dcPowerKw = 12.4)

        fun values(realSpeed: Double, dcPowerKw: Double) = DrivingValues(
            dcPowerOut = dcPowerKw,
            pedal = 40.0,
            totalPositiveTorque = 700.0,
            totalNegativeTorque = 0.0,
            totalPotentialResistiveWheelsTorque = -600.0,
            realSpeed = realSpeed,
            stateOfCharge = 64.5,
            rangeEstimate = 150.0,
            odometer = 12_000.0,
            tripMeterB = 120.0,
            tripEnergyB = 18.0,
        )

        fun hudState(values: DrivingValues): DrivingState = DrivingViewModel.stateOf(
            values,
            destinationOdometer = 12_060f,
            tripStart = TripStart(11_900f, 20f, 3f),
            milesMode = false,
        )
    }
}
