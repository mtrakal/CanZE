package lu.fisch.canze.ui.theme.modern

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Colours of the windshield mirror of the driving HUD (spec 3.1): pure black, so the reflection
 * shows light on black only. These are the only fixed colours outside the eco and data colours.
 */
object HudMirrorColors {
    /** The background: pure black. */
    val background: Color = Color.Black

    /** The content (speed, values): white with a little grey. */
    val content: Color = Color(0xFFE3E8EA)

    /** The track of the power ring. */
    val ringTrack: Color = Color(0xFF2A2F32)
}

/**
 * The dark modern scheme with the mirror's black surface and content colours. Nested in a
 * `MaterialTheme`, [ModernTheme.eco] then picks the dark eco colours, as the spec asks.
 */
fun hudMirrorColorScheme(): ColorScheme = modernColorScheme(dark = true).copy(
    surface = HudMirrorColors.background,
    background = HudMirrorColors.background,
    surfaceContainer = HudMirrorColors.background,
    onSurface = HudMirrorColors.content,
    onBackground = HudMirrorColors.content,
    onSurfaceVariant = HudMirrorColors.content,
    outlineVariant = HudMirrorColors.ringTrack,
)
