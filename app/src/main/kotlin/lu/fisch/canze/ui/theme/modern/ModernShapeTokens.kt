package lu.fisch.canze.ui.theme.modern

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Corner radii of the modern style (spec section 1.4). */
object ModernShapeTokens {
    val small = RoundedCornerShape(8.dp)
    val medium = RoundedCornerShape(12.dp)
    val chip = RoundedCornerShape(16.dp)
    val card = RoundedCornerShape(20.dp)
    val tile = RoundedCornerShape(24.dp)
    val hero = RoundedCornerShape(28.dp)

    /** State chips, buttons and the mirror toggle: a pill. */
    val full = RoundedCornerShape(percent = 50)
}

/** Material 3 shapes mapped onto the radii above. */
val modernShapes: Shapes = Shapes(
    extraSmall = ModernShapeTokens.small,
    small = ModernShapeTokens.medium,
    medium = ModernShapeTokens.chip,
    large = ModernShapeTokens.card,
    extraLarge = ModernShapeTokens.hero,
)
