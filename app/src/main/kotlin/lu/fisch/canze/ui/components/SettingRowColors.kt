package lu.fisch.canze.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The colours of the setting rows in the modern style; null (the default) draws them in the classic
 * CanZE colours with the platform-like switch.
 */
data class SettingRowColors(val divider: Color, val accent: Color, val title: Color, val summary: Color, val disabled: Color)

val LocalSettingRowColors = staticCompositionLocalOf<SettingRowColors?> { null }

/** The setting row colours of the current Material colour scheme (the modern style). */
@Composable
@ReadOnlyComposable
fun modernSettingRowColors(): SettingRowColors {
    val scheme = MaterialTheme.colorScheme
    return SettingRowColors(
        divider = scheme.outlineVariant,
        accent = scheme.primary,
        title = scheme.onSurface,
        summary = scheme.onSurfaceVariant,
        disabled = scheme.onSurface.copy(alpha = DISABLED_ALPHA),
    )
}

/** Material's alpha of disabled content. */
private const val DISABLED_ALPHA = 0.38f
