package lu.fisch.canze.ui.theme.modern

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlin.math.max
import kotlin.math.min
import lu.fisch.canze.domain.driving.eco.EcoState

class ModernColorsTest :
    ShouldSpec({
        val lightSurface = Color(0xFFF5FAFC)
        val darkSurface = Color(0xFF0E1415)

        should("use the light role values of the spec") {
            val scheme = modernColorScheme(dark = false)
            scheme.primary shouldBe Color(0xFF00677A)
            scheme.surface shouldBe Color(0xFFF5FAFC)
            scheme.surfaceContainerHighest shouldBe Color(0xFFDDE3E5)
            scheme.outline shouldBe Color(0xFF70787B)
            scheme.error shouldBe Color(0xFFBA1A1A)
            scheme.onSecondaryContainer shouldBe Color(0xFF051F25)
            scheme.onTertiaryContainer shouldBe Color(0xFF171937)
        }

        should("use the dark role values of the spec") {
            val scheme = modernColorScheme(dark = true)
            scheme.primary shouldBe Color(0xFF53D6F2)
            scheme.surface shouldBe Color(0xFF0E1415)
            scheme.surfaceContainerHighest shouldBe Color(0xFF303638)
            scheme.outline shouldBe Color(0xFF899295)
            scheme.error shouldBe Color(0xFFFFB4AB)
            scheme.onSecondaryContainer shouldBe Color(0xFFCDE7EF)
            scheme.onTertiaryContainer shouldBe Color(0xFFE1E0FF)
        }

        should("use the eco colours of the spec for each theme") {
            EcoColors.forDark(true) shouldBe EcoColors(
                regen = Color(0xFF4DA3FF),
                eco = Color(0xFF3DD68C),
                normal = Color(0xFF8FA6BE),
                high = Color(0xFFFF9A3C),
            )
            EcoColors.forDark(false) shouldBe EcoColors(
                regen = Color(0xFF0A66D9),
                eco = Color(0xFF11793F),
                normal = Color(0xFF4B6A89),
                high = Color(0xFFA84F00),
            )
        }

        should("colour the neutral state with the given colour") {
            EcoColors.DARK.colorOf(EcoState.NEUTRAL, Color.Gray) shouldBe Color.Gray
            EcoColors.DARK.colorOf(EcoState.ECO, Color.Gray) shouldBe Color(0xFF3DD68C)
        }

        should("keep every eco state at 4.5:1 or better on the surface of its theme") {
            for (state in EcoState.entries.filter { it != EcoState.NEUTRAL }) {
                contrast(EcoColors.LIGHT.colorOf(state, Color.Gray), lightSurface) shouldBeAtLeast 4.5
                contrast(EcoColors.DARK.colorOf(state, Color.Gray), darkSurface) shouldBeAtLeast 4.5
            }
        }

        should("keep the data colours fixed") {
            DataColors.energyIn shouldBe Color(0xFF1FA35B)
            DataColors.consumption shouldBe Color(0xFF3D8BFF)
            DataColors.warning shouldBe Color(0xFFE2780E)
        }

        should("use tabular numerals and the spec sizes for the live values") {
            val type = ModernTypeScale()
            type.displaySpeed.fontFeatureSettings shouldBe "tnum"
            type.displaySpeed.fontSize shouldBe 104.sp
            type.displayHud.fontSize shouldBe 132.sp
            type.heroValue.fontSize shouldBe 52.sp
            type.heroValueLarge.fontSize shouldBe 60.sp
            type.valueChip.fontSize shouldBe 24.sp
            type.heroValue.fontFamily shouldBe RobotoFlex
            type.body.fontFamily shouldBe FontFamily.Default
        }

        should("have the spacing scale of the spec") {
            ModernSpacing.xxs.value shouldBe 4f
            ModernSpacing.xs.value shouldBe 8f
            ModernSpacing.s.value shouldBe 10f
            ModernSpacing.m.value shouldBe 12f
            ModernSpacing.l.value shouldBe 16f
            ModernSpacing.xl.value shouldBe 24f
            ModernSpacing.screenPadding.value shouldBe 16f
            ModernSpacing.minTouch.value shouldBe 48f
        }
    })

/** WCAG contrast ratio of two opaque colours. */
private fun contrast(a: Color, b: Color): Double {
    val la = a.luminance().toDouble()
    val lb = b.luminance().toDouble()
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
}

private infix fun Double.shouldBeAtLeast(minimum: Double) {
    if (this < minimum) throw AssertionError("contrast $this is below $minimum")
}
