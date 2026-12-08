package lu.fisch.canze.ui.driving

import android.app.Application
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import kotlinx.coroutines.flow.MutableStateFlow
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.driving.ObserveDrivingUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.theme.modern.ModernTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The driving HUD route: the auto switch rule, the window effects of the windshield mirror
 * (max brightness, restored when it is off or the route leaves) and the landscape lock of an
 * explicitly opened HUD. The mirror toggle writes the settings.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class DrivingHudRouteTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theAutoSwitchOnlyForLandscapeInTheModernStyle() {
        assertTrue(showHud(landscape = true, uiStyle = UiStyle.MODERN, heightDp = 400))
        assertFalse(showHud(landscape = true, uiStyle = UiStyle.CLASSIC, heightDp = 400))
        assertFalse(showHud(landscape = false, uiStyle = UiStyle.MODERN, heightDp = 400))
        assertFalse(showHud(landscape = false, uiStyle = UiStyle.CLASSIC, heightDp = 400))
        assertFalse(showHud(landscape = true, uiStyle = UiStyle.MODERN, heightDp = 800))
    }

    @Test
    fun mirrorOnMeansMaxBrightness() {
        val settings = FakeSettingsRepository().apply { hudMirror = true }
        setHud(settings, lockLandscape = true)

        assertEquals(1f, brightness(), 0f)
    }

    @Test
    fun brightnessIsRestoredWhenTheMirrorIsSwitchedOff() {
        val settings = FakeSettingsRepository().apply { hudMirror = true }
        setHud(settings, lockLandscape = true)

        rule.onNodeWithTag(TOGGLE_TAG, useUnmergedTree = true).performClick()
        rule.waitForIdle()

        assertFalse(settings.hudMirror)
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, brightness(), 0f)
    }

    @Test
    fun brightnessIsRestoredWhenTheRouteLeaves() {
        val settings = FakeSettingsRepository().apply { hudMirror = true }
        var shown by mutableStateOf(true)
        val hud = hud(settings, lockLandscape = true)
        rule.setContent { ModernTheme { if (shown) hud() } }
        rule.waitForIdle()
        assertEquals(1f, brightness(), 0f)

        shown = false
        rule.waitForIdle()

        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, brightness(), 0f)
    }

    @Test
    fun toggleOnWritesTheSettingAndTheWindowFollows() {
        val settings = FakeSettingsRepository()
        setHud(settings, lockLandscape = true)
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, brightness(), 0f)

        rule.onNodeWithTag(TOGGLE_TAG, useUnmergedTree = true).performClick()
        rule.waitForIdle()

        assertTrue(settings.hudMirror)
        assertEquals(1f, brightness(), 0f)
    }

    @Test
    fun explicitHudLocksLandscapeUntilItLeaves() {
        var shown by mutableStateOf(true)
        val hud = hud(FakeSettingsRepository(), lockLandscape = true)
        rule.setContent { ModernTheme { if (shown) hud() } }
        rule.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, rule.activity.requestedOrientation)

        shown = false
        rule.waitForIdle()

        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, rule.activity.requestedOrientation)
    }

    @Test
    fun theAutoHudDoesNotLockTheOrientation() {
        setHud(FakeSettingsRepository(), lockLandscape = false)

        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, rule.activity.requestedOrientation)
    }

    @Test
    fun previousOrientationAndBrightnessAreRestored() {
        rule.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        rule.activity.window.attributes = rule.activity.window.attributes.apply { screenBrightness = 0.3f }
        val settings = FakeSettingsRepository().apply { hudMirror = true }
        var shown by mutableStateOf(true)
        val hud = hud(settings, lockLandscape = true)
        rule.setContent { ModernTheme { if (shown) hud() } }
        rule.waitForIdle()
        assertEquals(1f, brightness(), 0f)

        shown = false
        rule.waitForIdle()

        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, rule.activity.requestedOrientation)
        assertEquals(0.3f, brightness(), 0f)
    }

    private fun brightness(): Float = rule.activity.window.attributes.screenBrightness

    private fun setHud(settings: FakeSettingsRepository, lockLandscape: Boolean) {
        val hud = hud(settings, lockLandscape)
        rule.setContent { ModernTheme { hud() } }
        rule.waitForIdle()
    }

    /** The HUD route with its ViewModel built here, outside the composition. */
    private fun hud(settings: FakeSettingsRepository, lockLandscape: Boolean): @Composable () -> Unit {
        val viewModel = DrivingViewModel(ObserveDrivingUseCase(FakeObdRepository()), settings, milesMode = false)
        return {
            DrivingHudRoute(
                onBack = {},
                onBluetoothClick = {},
                lockLandscape = lockLandscape,
                viewModel = viewModel,
                connectionState = MutableStateFlow(ConnectionState.CONNECTED),
            )
        }
    }

    private companion object {
        const val TOGGLE_TAG = "hudMirrorToggle"
    }
}
