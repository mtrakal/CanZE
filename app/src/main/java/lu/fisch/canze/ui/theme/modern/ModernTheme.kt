package lu.fisch.canze.ui.theme.modern

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import lu.fisch.canze.domain.settings.ThemeMode

/**
 * The modern style: Material 3 roles, typography and shapes of the spec, plus the eco and data
 * colours and the spacing. [dynamicScheme] (Material You) replaces only the Material roles; the
 * eco and data colours stay fixed, so the driving colours mean the same in every theme.
 */
@Composable
fun ModernTheme(darkTheme: Boolean = isSystemInDarkTheme(), dynamicScheme: ColorScheme? = null, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = dynamicScheme ?: modernColorScheme(darkTheme),
        typography = modernTypography(),
        shapes = modernShapes,
        content = content,
    )
}

/**
 * The modern style for a setting, as `CanzeTheme(themeMode)`: [ThemeMode.DYNAMIC] takes the
 * wallpaper colours on Android 12 and later; every other case uses the modern palettes.
 */
@Composable
fun ModernTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = if (themeMode.usesDynamicColor(Build.VERSION.SDK_INT) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }
    ModernTheme(darkTheme = dark, dynamicScheme = scheme, content = content)
}

/**
 * Access to the modern tokens inside [ModernTheme]. The eco colours follow the surface of the
 * current scheme (dark or light), so they need no composition local; a dynamic scheme keeps them.
 */
object ModernTheme {
    val eco: EcoColors
        @Composable @ReadOnlyComposable get() =
            if (MaterialTheme.colorScheme.surface.luminance() < DARK_SURFACE_LUMINANCE) EcoColors.DARK else EcoColors.LIGHT

    /** The colour scale of the driving header background, light or dark like [eco]. */
    val dynamics: DynamicsColors
        @Composable @ReadOnlyComposable get() =
            if (MaterialTheme.colorScheme.surface.luminance() < DARK_SURFACE_LUMINANCE) DynamicsColors.DARK else DynamicsColors.LIGHT

    /** Fixed data colours; the same in every theme. */
    val data: DataColors
        get() = DataColors

    val type: ModernTypeScale = ModernTypeScale()

    val space: ModernSpacing
        get() = ModernSpacing

    private const val DARK_SURFACE_LUMINANCE = 0.5f
}
