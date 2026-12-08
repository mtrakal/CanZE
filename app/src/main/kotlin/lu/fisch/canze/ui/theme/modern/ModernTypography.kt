package lu.fisch.canze.ui.theme.modern

import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import lu.fisch.canze.R

/**
 * Roboto Flex (OFL, bundled as `res/font/roboto_flex.ttf`) for the live values. Variable fonts need
 * API 26; on 24 and 25 the system font is used, with the same sizes and weights.
 */
val RobotoFlex: FontFamily = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    FontFamily(
        Font(R.font.roboto_flex, FontWeight.Light, variationSettings = FontVariation.Settings(FontVariation.weight(300))),
        Font(R.font.roboto_flex, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
        Font(R.font.roboto_flex, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    )
} else {
    FontFamily.Default
}

/**
 * The type scale of the modern style (spec section 1.3). Live values use [RobotoFlex] with tabular
 * numerals (`tnum`); text roles use Roboto.
 */
@Immutable
class ModernTypeScale {
    /** Portrait speed, 104 / 104 sp. */
    val displaySpeed: TextStyle = live(104, 104, -2f, FontWeight.Light)

    /** HUD speed, 132 / 132 sp. */
    val displayHud: TextStyle = live(132, 132, -3f, FontWeight.Light)

    /** State of charge, 52 / 56 sp. */
    val heroValue: TextStyle = live(52, 56, 0f, FontWeight.Medium)

    /** Charging power, 60 / 64 sp. */
    val heroValueLarge: TextStyle = live(60, 64, 0f, FontWeight.Medium)

    /** HUD values, 36 / 40 sp. */
    val valueLarge: TextStyle = live(36, 40, 0f, FontWeight.Medium)

    /** kW line of the HUD, 30 sp. */
    val valueKw: TextStyle = live(30, 36, 0f, FontWeight.Medium)

    /** Value chips, 24 / 28 sp. */
    val valueChip: TextStyle = live(24, 28, 0f, FontWeight.Medium)

    /** Compact value chips, 22 / 26 sp. */
    val valueChipCompact: TextStyle = live(22, 26, 0f, FontWeight.Medium)

    /** App bar title, 22 / 28 sp. */
    val title: TextStyle = text(22, 28, FontWeight.Normal)

    /** Card title, 14 / 16 sp. */
    val cardTitle: TextStyle = text(14, 16, FontWeight.Medium)

    /** Body, 16 / 24 sp. */
    val body: TextStyle = text(16, 24, FontWeight.Normal)

    /** Label, 12 / 16 sp. */
    val label: TextStyle = text(12, 16, FontWeight.Normal)

    /** Android Auto row title, 28 / 32 sp. */
    val autoRowTitle: TextStyle = live(28, 32, 0f, FontWeight.Medium)

    /** Android Auto row text, 16 / 20 sp. */
    val autoRowText: TextStyle = text(16, 20, FontWeight.Normal)

    private fun live(size: Int, line: Int, letterSpacing: Float, weight: FontWeight): TextStyle =
        text(size, line, weight, letterSpacing, RobotoFlex).copy(fontFeatureSettings = TABULAR)

    private fun text(
        size: Int,
        line: Int,
        weight: FontWeight,
        letterSpacing: Float = 0f,
        family: FontFamily = FontFamily.Default,
    ): TextStyle = TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = letterSpacing.sp,
    )

    private companion object {
        const val TABULAR = "tnum"
    }
}

/** Material 3 typography mapped onto the modern scale, for the M3 components. */
fun modernTypography(type: ModernTypeScale = ModernTypeScale()): Typography = Typography(
    displayLarge = type.displayHud,
    headlineLarge = type.heroValue,
    titleLarge = type.title,
    titleMedium = type.cardTitle,
    bodyLarge = type.body,
    labelSmall = type.label,
)
