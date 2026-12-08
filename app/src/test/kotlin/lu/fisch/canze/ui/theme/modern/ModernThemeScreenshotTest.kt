package lu.fisch.canze.ui.theme.modern

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The modern tokens sheet: light, dark and Material You (fixed stand-in for the wallpaper). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernThemeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun tokens(name: String, dark: Boolean, dynamicScheme: ColorScheme? = null) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) { ModernTokenSheet() }
        }

    @Test
    fun tokensLight() = tokens("ModernTokens", dark = false)

    @Test
    fun tokensDark() = tokens("ModernTokens_dark", dark = true)

    @Test
    fun tokensDynamic() = tokens("ModernTokens_dynamic", dark = false, dynamicScheme = DynamicPreviewSchemes.of(false))
}
