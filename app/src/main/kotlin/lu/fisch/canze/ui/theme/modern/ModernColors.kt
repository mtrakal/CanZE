package lu.fisch.canze.ui.theme.modern

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import lu.fisch.canze.domain.driving.eco.EcoState

/**
 * Material 3 colour scheme of the modern style (spec section 1.1, seed teal #006C7E). The roles
 * of the spec are exact; the few roles it does not list (on-colours of the accents, containers of
 * the error, scrim, inverse) follow the Material 3 tonal palette of the same seed.
 */
fun modernColorScheme(dark: Boolean): ColorScheme = if (dark) darkScheme else lightScheme

private val lightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF00677A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB3EBFF),
    onPrimaryContainer = Color(0xFF001F27),
    inversePrimary = Color(0xFF53D6F2),
    secondary = Color(0xFF4A6269),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE7EF),
    onSecondaryContainer = Color(0xFF051F25),
    tertiary = Color(0xFF5B5B7E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE1E0FF),
    onTertiaryContainer = Color(0xFF171937),
    background = Color(0xFFF5FAFC),
    onBackground = Color(0xFF171D1F),
    surface = Color(0xFFF5FAFC),
    onSurface = Color(0xFF171D1F),
    surfaceVariant = Color(0xFFDCE4E7),
    onSurfaceVariant = Color(0xFF40484B),
    surfaceDim = Color(0xFFD5DBDE),
    surfaceBright = Color(0xFFF5FAFC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF4F6),
    surfaceContainer = Color(0xFFE9EFF1),
    surfaceContainerHigh = Color(0xFFE3E9EB),
    surfaceContainerHighest = Color(0xFFDDE3E5),
    outline = Color(0xFF70787B),
    outlineVariant = Color(0xFFBFC8CB),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    inverseSurface = Color(0xFF2C3133),
    inverseOnSurface = Color(0xFFEEF1F3),
    scrim = Color(0xFF000000),
)

private val darkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF53D6F2),
    onPrimary = Color(0xFF003641),
    primaryContainer = Color(0xFF004E5E),
    onPrimaryContainer = Color(0xFFAEEBFF),
    inversePrimary = Color(0xFF00677A),
    secondary = Color(0xFFB1CBD3),
    onSecondary = Color(0xFF1C3438),
    secondaryContainer = Color(0xFF334A51),
    onSecondaryContainer = Color(0xFFCDE7EF),
    tertiary = Color(0xFFC4C3EB),
    onTertiary = Color(0xFF2D2D4D),
    tertiaryContainer = Color(0xFF434465),
    onTertiaryContainer = Color(0xFFE1E0FF),
    background = Color(0xFF0E1415),
    onBackground = Color(0xFFDEE3E5),
    surface = Color(0xFF0E1415),
    onSurface = Color(0xFFDEE3E5),
    surfaceVariant = Color(0xFF3F484B),
    onSurfaceVariant = Color(0xFFBFC8CB),
    surfaceDim = Color(0xFF0E1415),
    surfaceBright = Color(0xFF343A3B),
    surfaceContainerLowest = Color(0xFF090F10),
    surfaceContainerLow = Color(0xFF161D1E),
    surfaceContainer = Color(0xFF1A2122),
    surfaceContainerHigh = Color(0xFF252B2D),
    surfaceContainerHighest = Color(0xFF303638),
    outline = Color(0xFF899295),
    outlineVariant = Color(0xFF3F484B),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFDEE3E5),
    inverseOnSurface = Color(0xFF2C3133),
    scrim = Color(0xFF000000),
)

/**
 * Eco driving colours (spec section 1.2): the same meaning in every theme, only the light or dark
 * value differs for contrast. They never follow Material You.
 */
@Immutable
data class EcoColors(val regen: Color, val eco: Color, val normal: Color, val high: Color) {
    /** The colour of [state]; [neutral] (the outline role at the use site) for [EcoState.NEUTRAL]. */
    fun colorOf(state: EcoState, neutral: Color): Color = when (state) {
        EcoState.NEUTRAL -> neutral
        EcoState.REGEN -> regen
        EcoState.ECO -> eco
        EcoState.NORMAL -> normal
        EcoState.HIGH -> high
    }

    companion object {
        val DARK = EcoColors(
            regen = Color(0xFF4DA3FF),
            eco = Color(0xFF3DD68C),
            normal = Color(0xFF8FA6BE),
            high = Color(0xFFFF9A3C),
        )
        val LIGHT = EcoColors(
            regen = Color(0xFF0A66D9),
            eco = Color(0xFF11793F),
            normal = Color(0xFF4B6A89),
            high = Color(0xFFA84F00),
        )

        fun forDark(dark: Boolean): EcoColors = if (dark) DARK else LIGHT
    }
}

/**
 * The colour scale of the driving header background: blue (regeneration, as the ZOE dashboard
 * keeps blue for charging), green (eco), then yellow, red and purple for more and more dynamic
 * driving. Like the ZOE dashboard the header is always dark: these glow out of a near-black base,
 * the same in every theme, and stay dark enough for its light text.
 */
@Immutable
data class DynamicsColors(val blue: Color, val green: Color, val yellow: Color, val red: Color, val purple: Color, val neutral: Color, val base: Color) {
    /** The colour at [dynamics] (0 blue, 1 green .. 4 purple, see `EcoThresholds.dynamicsOf`), blended between the stops. */
    fun colorAt(dynamics: Float): Color {
        val stops = listOf(blue, green, yellow, red, purple)
        val position = dynamics.takeIf { it.isFinite() }?.coerceIn(0f, stops.lastIndex.toFloat()) ?: 0f
        val index = position.toInt().coerceAtMost(stops.lastIndex - 1)
        return lerp(stops[index], stops[index + 1], position - index)
    }

    companion object {
        val GLOW = DynamicsColors(
            blue = Color(0xFF1C5FD9),
            green = Color(0xFF0E8C34),
            yellow = Color(0xFFB88A00),
            red = Color(0xFFC4302B),
            purple = Color(0xFF7A35C9),
            neutral = Color(0xFF3A4448),
            base = Color(0xFF05090B),
        )
    }
}

/** Fixed data colours, the same in every theme (spec section 1.2). */
object DataColors {
    val energyIn: Color = Color(0xFF1FA35B)
    val consumption: Color = Color(0xFF3D8BFF)
    val warning: Color = Color(0xFFE2780E)
    val heatLow: Color = Color(0xFFE2780E)
    val heatHigh: Color = Color(0xFF3D8BFF)

    /** The real state of charge line and bar. */
    val socReal: Color = Color(0xFF3D8BFF)

    /** The usable (user) state of charge line and bar. */
    val socUser: Color = Color(0xFF1FA35B)
}
