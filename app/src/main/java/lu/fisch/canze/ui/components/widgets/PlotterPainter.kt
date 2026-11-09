package lu.fisch.canze.ui.components.widgets

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import java.util.Locale
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.Drawable
import lu.fisch.canze.widgets.Plotter

/** The values as red dots joined by lines, the lowest and highest value at the top right. */
internal fun DrawScope.drawPlotter(plotter: Plotter, env: WidgetDrawEnv) {
    val x = plotter.x
    val y = plotter.y
    val width = plotter.width
    val height = plotter.height
    fillRect(plotter.background, x, y, width, height)
    strokeRect(plotter.foreground, x, y, width, height)

    val altSpace = PlotterGeometry.altSpace(plotter.minAlt, plotter.maxAlt, env.text)
    val graphWidth = PlotterGeometry.graphWidth(width, plotter.min, plotter.max, env.text, plotter.majorTicks) - altSpace
    val left = x + width - graphWidth
    val ticks = drawGraphTicks(plotter, graphWidth, env)
    // the frame keeps the colour of the ticks
    strokeRect(if (ticks) env.palette.gray else plotter.foreground, left, y, graphWidth, height)

    val values = plotter.valuesSnapshot()
    if (values.isEmpty()) {
        drawGraphTitle(plotter, graphWidth, env)
        return
    }
    val plot = PlotterGeometry.plot(values, graphWidth, height, plotter.min, plotter.max)
    val red = env.palette.red
    plot.points.forEachIndexed { i, point ->
        fillOval(red, left + point.x - DOT_RADIUS, y + point.y - DOT_RADIUS, DOT_SIZE, DOT_SIZE)
        if (i > 0) {
            val last = plot.points[i - 1]
            line(red, left + last.x, y + last.y, left + point.x, y + point.y)
        }
    }
    if (plotter.isShowValue) {
        val tx = x + width - PlotterGeometry.TEXT_INSET - altSpace
        val dy = env.text.height("Ip", PlotterGeometry.TEXT_SIZE) + PlotterGeometry.TEXT_SPACING
        val texts = listOf(plot.min, plot.max).zip(listOf("min: ", "max: ")) { value, label -> label + String.format(Locale.getDefault(), "%.2f", value) }
        texts.forEachIndexed { line, text ->
            val tw = env.text.width(text, PlotterGeometry.TEXT_SIZE)
            env.text.draw(this, text, (tx - tw).toFloat(), (y + dy * (line + 1)).toFloat(), PlotterGeometry.TEXT_SIZE, plotter.titleColor)
        }
    }
    drawGraphTitle(plotter, graphWidth, env)
}

/**
 * The scale of a graph: grey ticks and labels, the major ticks continued as light grey grid lines
 * across the graph. False when the widget has no ticks.
 */
internal fun DrawScope.drawGraphTicks(widget: Drawable, graphWidth: Int, env: WidgetDrawEnv): Boolean {
    val minorTicks = widget.minorTicks
    val majorTicks = widget.majorTicks
    if (minorTicks <= 0 && majorTicks <= 0) return false
    val y = widget.y
    val right = widget.x + widget.width
    val scaleX = right - graphWidth
    val gray = env.palette.gray
    for (tick in WidgetScale.vertical(minorTicks, majorTicks, widget.min, widget.max, widget.height.toDouble())) {
        val ay = (y + tick.position).toInt()
        if (minorTicks > 0) line(gray, scaleX - WidgetScale.MINOR_TICK, ay, scaleX, ay)
        val major = tick.majorIndex ?: continue
        if (majorTicks > 0) {
            line(env.palette.grayLight, scaleX - WidgetScale.MAJOR_TICK, ay, right, ay)
            line(gray, scaleX - WidgetScale.MAJOR_TICK, ay, scaleX, ay)
        }
        if (widget.isShowLabels) {
            val text = (widget.min + major * majorTicks).toString()
            val tw = env.text.width(text, SCALE_SIZE)
            val origin = WidgetScale.labelOrigin(tw, env.text.height(text, SCALE_SIZE), scaleX, y, tick.position, widget.height)
            env.text.draw(this, text, origin.x.toFloat(), origin.y.toFloat(), SCALE_SIZE, gray)
        }
    }
    return true
}

/** The title in the top left corner of the graph. */
internal fun DrawScope.drawGraphTitle(widget: Drawable, graphWidth: Int, env: WidgetDrawEnv) {
    val title = widget.title
    if (title.isEmpty()) return
    val th = env.text.height(title, PlotterGeometry.TEXT_SIZE)
    val tx = widget.x + widget.width - graphWidth + PlotterGeometry.TEXT_INSET
    env.text.draw(this, title, tx.toFloat(), (widget.y + th + PlotterGeometry.TEXT_SPACING).toFloat(), PlotterGeometry.TEXT_SIZE, widget.titleColor)
}

private const val DOT_RADIUS = 2
private const val DOT_SIZE = 2 * DOT_RADIUS + 1

@PreviewAll
@Composable
private fun PlotterPreview() = CanzePreview {
    val plotter = Plotter().apply {
        title = "Cell Voltages (V)"
        min = 3
        max = 5
        majorTicks = 1
        foreground = CanzeTheme.colors.widgetForeground
        background = CanzeTheme.colors.widgetBackground
        titleColor = CanzeTheme.colors.widgetForeground
        listOf(3.91, 3.93, 3.92, 3.95, 3.90, 3.94).forEachIndexed { i, v -> onFieldUpdateEvent(previewField(2, v, sid = "cell$i")) }
    }
    WidgetPreviewCanvas(plotter, Modifier.fillMaxWidth().height(CanzeTheme.dimens.appBarHeight * 4))
}
