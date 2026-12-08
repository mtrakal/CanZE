package lu.fisch.canze.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import lu.fisch.canze.domain.settings.ThemeMode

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
 * through the night mode of the activity configuration (`ComposeMainActivity`), which `isSystemInDarkTheme` reflects.
 *
 * With a [dynamicScheme] (Material You) the Material roles are that scheme and the UI chrome tokens
 * are derived from it ([dynamicCanzeColors]); [darkTheme] then only picks the fixed parts
 * (chart colours, alarm) and must match the scheme. Without one the tokens are today's palettes.
 */
@Composable
fun CanzeTheme(darkTheme: Boolean = isSystemInDarkTheme(), dynamicScheme: ColorScheme? = null, content: @Composable () -> Unit) {
    val colors = when {
        dynamicScheme != null -> dynamicCanzeColors(dynamicScheme, darkTheme)
        darkTheme -> DarkCanzeColors
        else -> LightCanzeColors
    }
    val text = CanzeTextStyles()
    CompositionLocalProvider(
        LocalCanzeColors provides colors,
        LocalCanzeTextStyles provides text,
        LocalCanzeSpacing provides CanzeSpacing(),
        LocalCanzeDimens provides CanzeDimens(),
    ) {
        MaterialTheme(
            colorScheme = dynamicScheme ?: colors.toColorScheme(darkTheme),
            typography = text.toTypography(),
            shapes = CanzeShapes,
            content = content,
        )
    }
}

/**
 * The app theme for a setting: [ThemeMode.DYNAMIC] takes the wallpaper colours of the system on
 * Android 12+ (light or dark as the system is); on older versions, and for every other mode, the
 * CanZE palettes (dark as the night mode, which the app sets from the mode, says).
 */
@Composable
fun CanzeTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = if (themeMode.usesDynamicColor(Build.VERSION.SDK_INT) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }
    CanzeTheme(darkTheme = dark, dynamicScheme = scheme, content = content)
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
