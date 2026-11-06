package lu.fisch.canze.ui.theme

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ThemeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tokensLight() = compose.screenshot("theme_tokens") { TokenSheet() }

    @Test
    fun tokensDark() = compose.screenshot("theme_tokens_dark", darkTheme = true) { TokenSheet() }
}
