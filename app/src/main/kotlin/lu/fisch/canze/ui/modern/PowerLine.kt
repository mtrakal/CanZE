package lu.fisch.canze.ui.modern

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The line below the gauge: the ECO badge while the ECO button of the car is on ([ecoMode]), and
 * the instantaneous power. In [EcoState.REGEN] the line also shows three chevrons and a battery
 * icon in the eco colour.
 */
@Composable
fun PowerLine(
    powerKw: Double?,
    eco: EcoState,
    ecoMode: Boolean,
    modifier: Modifier = Modifier,
    valueStyle: TextStyle = ModernTheme.type.valueLarge,
) {
    val ecoColor = ModernTheme.eco.colorOf(eco, MaterialTheme.colorScheme.outline)
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ecoMode) EcoChip(EcoState.ECO)
        if (eco == EcoState.REGEN) {
            if (ecoMode) Spacer(Modifier.width(8.dp))
            RegenGlyph(color = ecoColor)
        }
        if (ecoMode || eco == EcoState.REGEN) Spacer(Modifier.width(12.dp))
        Text(
            text = formatPowerKw(powerKw),
            style = valueStyle.copy(color = MaterialTheme.colorScheme.onSurface, letterSpacing = VALUE_TRACKING),
            maxLines = 1,
            modifier = Modifier.testTag(POWER_VALUE_TAG),
        )
    }
}

/** Power as shown and spoken: one decimal and the unit, `-` when there is no value. */
internal fun formatPowerKw(powerKw: Double?): String =
    if (powerKw == null || powerKw.isNaN()) {
        "-"
    } else {
        String.format(Locale.getDefault(), "%.1f kW", powerKw)
    }

/** Three chevrons pointing into a battery icon: the regeneration flow. */
@Composable
private fun RegenGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = 56.dp, height = 24.dp)) {
        val stroke = 2.dp.toPx()
        val bodyWidth = 26.dp.toPx()
        val bodyHeight = 14.dp.toPx()
        val top = (size.height - bodyHeight) / 2f
        val centreY = size.height / 2f

        drawRoundRect(
            color = color,
            topLeft = Offset(0f, top),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(width = stroke),
        )
        drawRect(
            color = color,
            topLeft = Offset(bodyWidth, centreY - 3.dp.toPx()),
            size = Size(2.dp.toPx(), 6.dp.toPx()),
        )
        drawRect(
            color = color,
            topLeft = Offset(3.dp.toPx(), top + 3.dp.toPx()),
            size = Size((bodyWidth - 6.dp.toPx()) * BATTERY_FILL, bodyHeight - 6.dp.toPx()),
        )
        for (i in 0..2) {
            val tipX = 34.dp.toPx() + i * 8.dp.toPx()
            val armX = tipX + 6.dp.toPx()
            drawLine(color, Offset(armX, centreY - 5.dp.toPx()), Offset(tipX, centreY), stroke, StrokeCap.Round)
            drawLine(color, Offset(tipX, centreY), Offset(armX, centreY + 5.dp.toPx()), stroke, StrokeCap.Round)
        }
    }
}

private const val POWER_VALUE_TAG = "powerLine"

/** Share of the battery icon inside its body that is filled. */
private const val BATTERY_FILL = 0.6f

/** Slight tightening so "-100.0 kW" fits in about 160 dp; the figures stay tabular. */
private val VALUE_TRACKING = (-0.6).sp

@PreviewAll
@Composable
private fun PowerLineEcoPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { PowerLine(9.6, EcoState.ECO, ecoMode = true) }
}

@PreviewAll
@Composable
private fun PowerLineRegenPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { PowerLine(-35.0, EcoState.REGEN, ecoMode = true) }
}

@PreviewAll
@Composable
private fun PowerLineNormalPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { PowerLine(28.4, EcoState.NORMAL, ecoMode = false) }
}

@PreviewAll
@Composable
private fun PowerLineHighPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { PowerLine(63.0, EcoState.HIGH, ecoMode = false) }
}

@PreviewAll
@Composable
private fun PowerLineNeutralPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { PowerLine(null, EcoState.NEUTRAL, ecoMode = false) }
}
