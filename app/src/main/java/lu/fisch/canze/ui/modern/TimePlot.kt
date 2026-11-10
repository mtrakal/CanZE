package lu.fisch.canze.ui.modern

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * A live time plot of the modern style: the last [windowMs] up to [nowMs] from left to right, the
 * values from [yMin] to [yMax], a grid line and a label at every [yTicks] value, and the three
 * [xLabels] (left, middle, right) under it. Lines are 2.5 dp with round joins.
 */
@Composable
fun TimePlot(
    series: List<PlotSeries>,
    nowMs: Long,
    windowMs: Long,
    yMin: Double,
    yMax: Double,
    yTicks: List<Double>,
    xLabels: List<String>,
    modifier: Modifier = Modifier,
    plotHeight: Dp = PLOT_HEIGHT,
) {
    val scheme = MaterialTheme.colorScheme
    val labelStyle = ModernTheme.type.label.copy(color = scheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(plotHeight),
        ) {
            val labels = yTicks.map { measurer.measure(format(it), labelStyle) }
            val left = (labels.maxOfOrNull { it.size.width } ?: 0) + LABEL_GAP.toPx()
            val width = size.width - left
            fun y(value: Double): Float = (size.height * (1 - (value - yMin) / (yMax - yMin))).toFloat()
            yTicks.forEachIndexed { i, tick ->
                val ty = y(tick)
                drawLine(scheme.outlineVariant, Offset(left, ty), Offset(size.width, ty), strokeWidth = GRID.toPx())
                val label = labels[i]
                val top = (ty - label.size.height / 2f).coerceIn(0f, size.height - label.size.height)
                drawText(label, topLeft = Offset(0f, top))
            }
            series.forEach { line ->
                drawSeries(line, left, width, nowMs, windowMs, ::y)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = X_LABEL_TOP),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            xLabels.forEach { Text(it, style = labelStyle, maxLines = 1) }
        }
    }
}

private fun DrawScope.drawSeries(line: PlotSeries, left: Float, width: Float, nowMs: Long, windowMs: Long, y: (Double) -> Float) {
    val path = Path()
    var drawing = false
    line.points.forEach { (time, value) ->
        val x = left + width * (1 - (nowMs - time).toFloat() / windowMs)
        if (!value.isFinite() || x < left) {
            drawing = false
        } else if (drawing) {
            path.lineTo(x, y(value))
        } else {
            path.moveTo(x, y(value))
            drawing = true
        }
    }
    drawPath(path, line.color, style = Stroke(LINE.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A tick label: whole numbers without decimals. */
private fun format(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

private val PLOT_HEIGHT = 120.dp
private val LABEL_GAP = 6.dp
private val GRID = 1.dp
private val LINE = 2.5.dp
private val X_LABEL_TOP = 2.dp

@PreviewAll
@Composable
private fun TimePlotPreview() = CanzePreview {
    ModernTheme {
        val minute = 60_000L
        TimePlot(
            series = listOf(
                PlotSeries((0..30).map { it * minute to 70.0 + it * 0.2 }, DataColors.socReal),
                PlotSeries((0..30).map { it * minute to 66.0 + it * 0.2 }, DataColors.socUser),
            ),
            nowMs = 30 * minute,
            windowMs = 30 * minute,
            yMin = 0.0,
            yMax = 120.0,
            yTicks = listOf(0.0, 40.0, 80.0, 120.0),
            xLabels = listOf("-30 min", "-15 min", "now"),
            modifier = Modifier.padding(16.dp),
        )
    }
}
