package lu.fisch.canze.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalCanzeColors = staticCompositionLocalOf { LightCanzeColors }
private val LocalCanzeTextStyles = staticCompositionLocalOf { CanzeTextStyles() }
private val LocalCanzeSpacing = staticCompositionLocalOf { CanzeSpacing() }
private val LocalCanzeDimens = staticCompositionLocalOf { CanzeDimens() }

/**
 * The app theme: today's look as design tokens. Every Compose screen is wrapped in it and takes
 * colours, text styles and sizes only from here ([CanzeTheme.colors], `.text`, `.spacing`,
 * `.dimens`) or from `MaterialTheme`, which is derived from the same tokens.
 *
 * [darkTheme] follows the system by default; the app setting (Settings > Theme) is applied
 * through `AppCompatDelegate.setDefaultNightMode`, which `isSystemInDarkTheme` reflects.
 */
@Composable
fun CanzeTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkCanzeColors else LightCanzeColors
    val text = CanzeTextStyles()
    CompositionLocalProvider(
        LocalCanzeColors provides colors,
        LocalCanzeTextStyles provides text,
        LocalCanzeSpacing provides CanzeSpacing(),
        LocalCanzeDimens provides CanzeDimens(),
    ) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(darkTheme),
            typography = text.toTypography(),
            shapes = CanzeShapes,
            content = content,
        )
    }
}

/** Access to the tokens inside [CanzeTheme]. */
object CanzeTheme {
    val colors: CanzeColors
        @Composable @ReadOnlyComposable get() = LocalCanzeColors.current

    val text: CanzeTextStyles
        @Composable @ReadOnlyComposable get() = LocalCanzeTextStyles.current

    val spacing: CanzeSpacing
        @Composable @ReadOnlyComposable get() = LocalCanzeSpacing.current

    val dimens: CanzeDimens
        @Composable @ReadOnlyComposable get() = LocalCanzeDimens.current
}
