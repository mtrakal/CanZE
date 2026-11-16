package lu.fisch.canze.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDateTime
import java.time.ZoneId
import lu.fisch.canze.ui.components.LocalWidgetClock
import lu.fisch.canze.ui.theme.CanzeTheme

/**
 * Screenshot tests of the Compose screens (Roborazzi on Robolectric, no device).
 *
 * The images go to `docs/screenshots/compose/<name>.png`, next to the View baselines in
 * `docs/screenshots/xml` they have to match. Record them with
 * `./gradlew :app:recordRoborazziFdroidDebug`, check against the recorded ones with
 * `./gradlew :app:verifyRoborazziFdroidDebug`; a plain unit test run only renders.
 *
 * Tests run in the geometry of the app window on the baseline emulator ([PHONE]): 1080 × 2400 px
 * at 420 dpi minus the status bar (132 px) and the navigation bar (126 px). A Compose image then
 * lines up with the `xml/` image shifted down by 132 px.
 */
const val PHONE = "w411dp-h816dp-420dpi"

/** The landscape phone size of the driving HUD (spec 3.1: 832 x 378 dp usable). */
const val LANDSCAPE = "w844dp-h390dp-420dpi"

/** An unfolded foldable (Pixel Fold class, plan 4). */
const val FOLDABLE = "w673dp-h841dp-420dpi"

/** A tablet in landscape (plan 4). */
const val TABLET = "w1280dp-h800dp-xhdpi"

/** A desktop or ChromeOS window (plan 4). */
const val DESKTOP = "w1920dp-h1080dp-mdpi"

/** Directory of the Compose screenshots, relative to the `app` module. */
const val SCREENSHOTS = "../docs/screenshots/compose"

/** The time of the screenshots (local time zone, so the time axis texts do not depend on it). */
private val SCREENSHOT_TIME = LocalDateTime.of(2026, 1, 1, 12, 0, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** [dynamicScheme]: a fixed stand-in for the Material You colours (Robolectric has no wallpaper). */
fun ComposeContentTestRule.screenshot(
    name: String,
    darkTheme: Boolean = false,
    dynamicScheme: ColorScheme? = null,
    content: @Composable () -> Unit,
) {
    setContent {
        // the time plots draw the time: a fixed one keeps their grid and time axis the same on every run
        CompositionLocalProvider(LocalWidgetClock provides { SCREENSHOT_TIME }) {
            CanzeTheme(darkTheme = darkTheme, dynamicScheme = dynamicScheme) { content() }
        }
    }
    onRoot().captureRoboImage("$SCREENSHOTS/$name.png")
}
