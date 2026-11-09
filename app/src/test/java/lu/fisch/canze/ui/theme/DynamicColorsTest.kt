package lu.fisch.canze.ui.theme

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Material You: the chrome tokens come from the dynamic roles, the meaningful colours stay; light and dark are as before. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class DynamicColorsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun chromeTokensTakeTheDynamicRoles() {
        for (dark in listOf(false, true)) {
            val scheme = DynamicPreviewSchemes.of(dark)
            val colors = dynamicCanzeColors(scheme, dark)

            colors.background shouldBe scheme.background
            colors.onBackground shouldBe scheme.onBackground
            colors.accent shouldBe scheme.primary
            colors.appBar shouldBe scheme.surfaceContainer
            colors.onAppBar shouldBe scheme.onSurface
            colors.button shouldBe scheme.secondaryContainer
            colors.onButton shouldBe scheme.onSecondaryContainer
            colors.floating shouldBe scheme.surfaceContainerHigh
            colors.widgetBackground shouldBe scheme.surfaceContainerLow
            colors.widgetForeground shouldBe scheme.onSurface
            colors.settingAccent shouldBe scheme.primary
        }
    }

    @Test
    fun meaningfulColoursStayFixed() {
        for (dark in listOf(false, true)) {
            val base = if (dark) DarkCanzeColors else LightCanzeColors
            val colors = dynamicCanzeColors(DynamicPreviewSchemes.of(dark), dark)

            colors.chart shouldBe base.chart
            colors.alarm shouldBe base.alarm
            colors.selection shouldBe base.selection
        }
    }

    @Test
    fun themeUsesTheDynamicSchemeAsMaterialColors() {
        var colors: CanzeColors? = null
        var primary: Color? = null
        compose.setContent {
            CanzeTheme(darkTheme = false, dynamicScheme = DynamicPreviewSchemes.light) {
                colors = CanzeTheme.colors
                primary = MaterialTheme.colorScheme.primary
            }
        }
        compose.waitForIdle()

        colors shouldBe dynamicCanzeColors(DynamicPreviewSchemes.light, dark = false)
        primary shouldBe DynamicPreviewSchemes.light.primary
    }

    @Test
    fun lightAndDarkAreTheCanzePalettes() {
        val seen = mutableListOf<CanzeColors>()
        compose.setContent {
            CanzeTheme(darkTheme = false) { seen += CanzeTheme.colors }
            CanzeTheme(darkTheme = true) { seen += CanzeTheme.colors }
        }
        compose.waitForIdle()

        seen shouldBe listOf(LightCanzeColors, DarkCanzeColors)
    }

    @Test
    @Config(sdk = [30])
    fun belowAndroid12DynamicFallsBackToTheCanzePalette() {
        var colors: CanzeColors? = null
        compose.setContent { CanzeTheme(ThemeMode.DYNAMIC) { colors = CanzeTheme.colors } }
        compose.waitForIdle()

        colors shouldBe LightCanzeColors
    }
}
