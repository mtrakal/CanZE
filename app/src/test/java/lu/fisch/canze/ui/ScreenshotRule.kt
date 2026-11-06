package lu.fisch.canze.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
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

/** Directory of the Compose screenshots, relative to the `app` module. */
const val SCREENSHOTS = "../docs/screenshots/compose"

fun ComposeContentTestRule.screenshot(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
    setContent { CanzeTheme(darkTheme = darkTheme) { content() } }
    onRoot().captureRoboImage("$SCREENSHOTS/$name.png")
}
