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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** A legend entry of a [TimePlot]: a short line ([dashed] for a right-axis series) and the label. */
@Composable
fun PlotLegend(label: String, color: Color, dashed: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(LINE_LENGTH, STROKE)) {
            val dash = if (dashed) PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH.toPx())) else null
            drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), size.height, pathEffect = dash)
        }
        Spacer(Modifier.width(LABEL_GAP))
        Text(label, style = ModernTheme.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

private val LINE_LENGTH = 16.dp
private val STROKE = 2.5.dp
private val DASH = 4.dp
private val LABEL_GAP = 6.dp

@PreviewAll
@Composable
private fun PlotLegendPreview() = CanzePreview {
    ModernTheme {
        PlotLegend("Range", DataColors.consumption, dashed = true, Modifier.padding(16.dp))
    }
}
