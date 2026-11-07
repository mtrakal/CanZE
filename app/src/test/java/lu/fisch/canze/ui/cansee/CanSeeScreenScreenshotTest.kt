package lu.fisch.canze.ui.cansee

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.SettingsScaffold
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** No XML baseline (only offered for a CanSee dongle): check against `activity_can_see.xml`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class CanSeeScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun capture(name: String, darkTheme: Boolean) {
        val title = RuntimeEnvironment.getApplication().getString(R.string.title_activity_can_see)
        compose.screenshot(name, darkTheme) {
            SettingsScaffold(title, onBack = {}, onCancel = null) {
                CanSeeScreen(CanSeeState(), onIntent = {})
            }
        }
    }

    @Test
    fun light() = capture("CanSeeScreen", darkTheme = false)

    @Test
    fun dark() = capture("CanSeeScreen_dark", darkTheme = true)
}
