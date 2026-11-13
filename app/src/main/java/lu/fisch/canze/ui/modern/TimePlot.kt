package lu.fisch.canze.ui.modern

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import lu.fisch.canze.classes.SafeDriving
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * A live time plot of the modern style: the last [windowMs] up to [nowMs] from left to right, the
 * values on [axis] (a grid line and a label at every tick), optionally a [rightAxis] for the
 * [PlotSeries.right] series (labels only), [verticalLines] grid lines across the time, and the three
 * [xLabels] (left, middle, right) under it. Lines are 2.5 dp with round joins. A [plotHeight] of
 * [Dp.Unspecified] fills the height the x labels leave (give [modifier] a height then).
 *
 * A tap opens the plot full screen with its [title] and the legend of the labelled series (as a
 * tapped classic plot; not while driving in the safe driving mode); [expandable] false for that view.
 */
@Composable
fun TimePlot(
    series: List<PlotSeries>,
    nowMs: Long,
    windowMs: Long,
    axis: PlotAxis,
    xLabels: List<String>,
    modifier: Modifier = Modifier,
    plotHeight: Dp = PLOT_HEIGHT,
    rightAxis: PlotAxis? = null,
    verticalLines: Int = 0,
    title: String = "",
    expandable: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val labelStyle = ModernTheme.type.label.copy(color = scheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    var expanded by rememberSaveable { mutableStateOf(false) }
    if (expanded) {
        FullScreenPlot(title, series, onClose = { expanded = false }) {
            TimePlot(series, nowMs, windowMs, axis, xLabels, Modifier.weight(1f), Dp.Unspecified, rightAxis, verticalLines, expandable = false)
        }
    }
    val tapped = if (expandable) Modifier.clickable(onClickLabel = title.ifEmpty { null }) { if (SafeDriving.isSafe) expanded = true } else Modifier
    Column(modifier.then(tapped).testTag(if (expandable) TIME_PLOT_TAG else FULL_SCREEN_PLOT_TAG)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .then(if (plotHeight == Dp.Unspecified) Modifier.weight(1f) else Modifier.height(plotHeight)),
        ) {
            val labels = axis.ticks.map { measurer.measure(format(it), labelStyle) }
            val rightLabels = rightAxis?.ticks.orEmpty().map { measurer.measure(format(it), labelStyle) }
            val left = (labels.maxOfOrNull { it.size.width } ?: 0) + LABEL_GAP.toPx()
            val right = size.width - (rightLabels.maxOfOrNull { it.size.width + LABEL_GAP.toPx() } ?: 0f)
            val width = right - left
            fun y(on: PlotAxis, value: Double): Float = (size.height * (1 - (value - on.min) / (on.max - on.min))).toFloat()
            for (i in 1..verticalLines) {
                val x = left + width * i / (verticalLines + 1)
                drawLine(scheme.outlineVariant, Offset(x, 0f), Offset(x, size.height), strokeWidth = GRID.toPx())
            }
            axis.ticks.forEachIndexed { i, tick ->
                val ty = y(axis, tick)
                drawLine(scheme.outlineVariant, Offset(left, ty), Offset(right, ty), strokeWidth = GRID.toPx())
                drawText(labels[i], topLeft = Offset(0f, labelTop(ty, labels[i].size.height.toFloat())))
            }
            rightAxis?.ticks?.forEachIndexed { i, tick ->
                val label = rightLabels[i]
                drawText(label, topLeft = Offset(size.width - label.size.width, labelTop(y(rightAxis, tick), label.size.height.toFloat())))
            }
            series.forEach { line ->
                val on = if (line.right && rightAxis != null) rightAxis else axis
                drawSeries(line, left, width, nowMs, windowMs) { y(on, it) }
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

/** A plot over the whole screen: [title], the [plot] and the legend of the labelled [series]; a tap or back closes it. */
@Composable
private fun FullScreenPlot(title: String, series: List<PlotSeries>, onClose: () -> Unit, plot: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(scheme.surface)
                .clickable(onClick = onClose)
                .padding(FULL_SCREEN_PADDING),
        ) {
            if (title.isNotEmpty()) {
                Text(title, Modifier.padding(bottom = TITLE_GAP), style = ModernTheme.type.title, color = scheme.onSurface)
            }
            plot()
            FlowRow(Modifier.padding(top = TITLE_GAP), horizontalArrangement = Arrangement.spacedBy(LEGEND_GAP)) {
                series.filter { it.label.isNotEmpty() }.forEach { PlotLegend(it.label, it.color, dashed = it.right) }
            }
        }
    }
}

/** The top of a tick label centred on [y], kept inside the plot. */
private fun DrawScope.labelTop(y: Float, height: Float): Float = (y - height / 2f).coerceIn(0f, size.height - height)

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
    val dash = if (line.right) PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH.toPx())) else null
    drawPath(path, line.color, style = Stroke(LINE.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash))
}

/** A tick label: whole numbers without decimals. */
private fun format(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

internal const val TIME_PLOT_TAG = "timePlot"
internal const val FULL_SCREEN_PLOT_TAG = "fullScreenPlot"
private val PLOT_HEIGHT = 120.dp
private val LABEL_GAP = 6.dp
private val GRID = 1.dp
private val LINE = 2.5.dp
private val X_LABEL_TOP = 2.dp
private val DASH = 6.dp
private val FULL_SCREEN_PADDING = 16.dp
private val TITLE_GAP = 8.dp
private val LEGEND_GAP = 16.dp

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
            axis = PlotAxis(0.0, 120.0, listOf(0.0, 40.0, 80.0, 120.0)),
            xLabels = listOf("-30 min", "-15 min", "now"),
            modifier = Modifier.padding(16.dp),
        )
    }
}

@PreviewAll
@Composable
private fun TimePlotTwoAxesPreview() = CanzePreview {
    ModernTheme {
        val minute = 60_000L
        TimePlot(
            series = listOf(
                PlotSeries((0..10).map { it * minute to (it % 4) * 15.0 - 10 }, DataColors.consumption),
                PlotSeries((0..10).map { it * minute to 80.0 - it }, DataColors.energyIn, right = true),
            ),
            nowMs = 10 * minute,
            windowMs = 10 * minute,
            axis = PlotAxis(-30.0, 60.0, listOf(-30.0, 0.0, 30.0, 60.0)),
            rightAxis = PlotAxis(0.0, 100.0, listOf(0.0, 50.0, 100.0)),
            verticalLines = 5,
            xLabels = listOf("-10 min", "-5 min", "now"),
            modifier = Modifier.padding(16.dp),
        )
    }
}
