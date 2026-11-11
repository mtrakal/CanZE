package lu.fisch.canze.ui.range

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.modern.PlotAxis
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

/** The modern range screen in light, dark, Material You and before the first value; the slider sets the loss. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernRangeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = RangeState(
        carRange = "151.3",
        canzeRange = "150.0 - 180.0 - 250.0",
        lossProgress = 60,
        lossText = "10%",
        // 20 minutes of driving, a point every 30 s
        history = RangeHistory(
            range = (0..40).map { it * 30_000L to 160.0 - it * 0.8 },
            energy = (0..40).map { it * 30_000L to 30.0 - it * 0.15 },
            nowMs = 40 * 30_000L,
        ),
    )

    private fun shot(
        name: String,
        dark: Boolean = false,
        dynamicScheme: ColorScheme? = null,
        state: RangeState = sample,
        onIntent: (RangeIntent) -> Unit = {},
    ) = compose.screenshot(name, dark, dynamicScheme) {
        ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
            val scheme = MaterialTheme.colorScheme
            ConnectionScaffold(
                context.getString(R.string.title_activity_range),
                ConnectionState.CONNECTED,
                onBack = {},
                onBluetoothClick = {},
                containerColor = scheme.surface,
                appBarColor = scheme.surface,
                onAppBarColor = scheme.onSurface,
            ) {
                ModernRangeScreen(state, onIntent, debugText = "654.42 ... fail")
            }
        }
    }

    @Test
    fun light() = shot("RangeModern")

    @Test
    fun dark() = shot("RangeModern_dark", dark = true)

    @Test
    fun dynamic() = shot("RangeModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() {
        shot("RangeModern_nodata", state = RangeState(canzeRange = "0.0 - 0.0 - 0.0", lossProgress = 50, lossText = "0%"))
        compose.onNodeWithText("0%").assertIsDisplayed()
    }

    @Test
    fun theSliderSetsTheLoss() {
        val intents = mutableListOf<RangeIntent>()
        shot("RangeModern_slider", onIntent = { intents += it })
        compose.onNodeWithTag(LOSS_SLIDER_TAG).performTouchInput { swipeRight() }
        assertTrue(intents.isNotEmpty())
        assertTrue("the loss moved right", (intents.last() as RangeIntent.SetLoss).progress > sample.lossProgress)
    }

    @Test
    fun theAxesGrowWithTheValues() {
        assertEquals(PlotAxis(0.0, 160.0, listOf(0.0, 40.0, 80.0, 120.0, 160.0)), growingAxis(120.0, 160.0, 10.0))
        assertEquals(PlotAxis(0.0, 320.0, listOf(0.0, 80.0, 160.0, 240.0, 320.0)), growingAxis(301.0, 160.0, 10.0))
        assertEquals(PlotAxis(0.0, 60.0, listOf(0.0, 15.0, 30.0, 45.0, 60.0)), growingAxis(41.0, 40.0, 5.0))
    }
}
