package lu.fisch.canze.ui.modern

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * A round gauge for one value: the open ring of the power gauge (260 degrees, open at the bottom),
 * the arc from 0 (or [min] when 0 is outside the range) to [value] in [color] ([negativeColor]
 * below 0), the [valueText] and [unit] in the middle and the [label] in the opening. No arc for null or NaN.
 */
@Composable
fun ArcGauge(
    label: String,
    value: Double?,
    valueText: String,
    min: Double,
    max: Double,
    color: Color,
    modifier: Modifier = Modifier,
    unit: String = "",
    negativeColor: Color = color,
) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Box(modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = STROKE.toPx()
            val diameter = size.minDimension - stroke
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            drawArc(scheme.outlineVariant, START_DEG, SWEEP_DEG, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            val sweep = valueSweep(value, min, max)
            if (sweep != null) {
                val from = START_DEG + SWEEP_DEG * fraction(origin(min, max), min, max)
                val arcColor = if ((value ?: 0.0) < 0.0) negativeColor else color
                drawArc(arcColor, from, sweep, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(valueText, style = type.valueChip, color = scheme.onSurface, maxLines = 1)
            if (unit.isNotEmpty()) Text(unit, style = type.label, color = scheme.onSurfaceVariant, maxLines = 1)
        }
        // the label sits in the opening of the ring
        Text(
            label,
            Modifier.align(Alignment.BottomCenter).padding(bottom = LABEL_BOTTOM),
            style = type.cardTitle,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The sweep of the value arc in degrees (negative: counter-clockwise), null without a value. */
internal fun valueSweep(value: Double?, min: Double, max: Double): Float? {
    if (value == null || !value.isFinite()) return null
    return SWEEP_DEG * (fraction(value, min, max) - fraction(origin(min, max), min, max))
}

/** Where the arc starts: 0 when the range holds it, else the end of the range nearest to 0. */
private fun origin(min: Double, max: Double): Double = 0.0.coerceIn(min, max)

private fun fraction(value: Double, min: Double, max: Double): Float = ((value.coerceIn(min, max) - min) / (max - min)).toFloat()

private const val START_DEG = 140f
private const val SWEEP_DEG = 260f
private val STROKE = 12.dp
private val LABEL_BOTTOM = 4.dp

@PreviewAll
@Composable
private fun ArcGaugePreview() = CanzePreview {
    ModernTheme {
        ArcGauge("Power", -12.5, "-12.5", min = -30.0, max = 70.0, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(16.dp), unit = "kW")
    }
}
