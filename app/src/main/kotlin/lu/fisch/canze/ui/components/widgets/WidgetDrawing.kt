package lu.fisch.canze.ui.components.widgets

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativePaint
import lu.fisch.canze.ui.theme.ChartColors
import lu.fisch.canze.ui.theme.WidgetPalette
import lu.fisch.canze.widgets.Bar
import lu.fisch.canze.widgets.BarGraph
import lu.fisch.canze.widgets.BatteryBar
import lu.fisch.canze.widgets.Drawable
import lu.fisch.canze.widgets.Kompass
import lu.fisch.canze.widgets.Label
import lu.fisch.canze.widgets.Plotter
import lu.fisch.canze.widgets.Tacho
import lu.fisch.canze.widgets.Timeplot

/**
 * What a widget needs besides its state to be drawn: the text paint, the fixed colours and whether
 * the screen is in landscape (the time plots use bigger texts then) and the clock of the time plots.
 */
internal class WidgetDrawEnv(
    val text: WidgetTextPaint = WidgetTextPaint(),
    val palette: ChartColors = WidgetPalette,
    val screenLandscape: Boolean = false,
    /** The time of the time plots (grid and time axis); screenshots fix it. */
    val nowMillis: () -> Long = System::currentTimeMillis,
)

/**
 * Draws [drawable] at its position and size (set by the caller) as the former `lu.fisch.awt` drawing
 * did: the same pixel geometry, hairlines, anti-aliasing and platform text.
 */
internal fun DrawScope.drawWidget(drawable: Drawable, env: WidgetDrawEnv) {
    when (drawable) {
        is Label -> drawLabel(drawable, env)
        is Bar -> drawBar(drawable, env)
        is BatteryBar -> drawBatteryBar(drawable, env)
        is BarGraph -> drawBarGraph(drawable, env)
        is Plotter -> drawPlotter(drawable, env)
        is Timeplot -> drawTimeplot(drawable, env)
        is Kompass -> drawKompass(drawable, env)
        is Tacho -> drawTacho(drawable, env)
        else -> Unit
    }
}

/* The primitives of the widgets, in whole pixels as `lu.fisch.awt.Graphics` had them. */

/** A one pixel (hairline) rectangle outline. */
internal fun DrawScope.strokeRect(color: Color, x: Number, y: Number, width: Number, height: Number) {
    drawRect(color, Offset(x.toFloat(), y.toFloat()), Size(width.toFloat(), height.toFloat()), style = HAIRLINE)
}

internal fun DrawScope.fillRect(color: Color, x: Number, y: Number, width: Number, height: Number) {
    drawRect(color, Offset(x.toFloat(), y.toFloat()), Size(width.toFloat(), height.toFloat()))
}

/** A rectangle filled with a gradient [shader]. */
internal fun DrawScope.fillRect(shader: Shader, x: Number, y: Number, width: Number, height: Number) {
    val left = x.toFloat()
    val top = y.toFloat()
    drawIntoCanvas { it.drawRect(left, top, left + width.toFloat(), top + height.toFloat(), gradientPaint(shader, alpha = 1f)) }
}

/** A hairline from ([x1], [y1]) to ([x2], [y2]). */
internal fun DrawScope.line(color: Color, x1: Number, y1: Number, x2: Number, y2: Number) {
    drawLine(color, Offset(x1.toFloat(), y1.toFloat()), Offset(x2.toFloat(), y2.toFloat()))
}

internal fun DrawScope.fillOval(color: Color, x: Number, y: Number, width: Number, height: Number) {
    drawOval(color, Offset(x.toFloat(), y.toFloat()), Size(width.toFloat(), height.toFloat()))
}

/** A polygon filled with [color] or a gradient [shader] (at the alpha of [color]), closed from the last point. */
internal fun DrawScope.fillPolygon(color: Color, points: List<Point>, shader: Shader? = null) {
    if (points.isEmpty()) return
    val path = Path()
    val last = points.last()
    path.moveTo(last.x.toFloat(), last.y.toFloat())
    points.forEach { path.lineTo(it.x.toFloat(), it.y.toFloat()) }
    if (shader == null) drawPath(path, color) else drawIntoCanvas { it.drawPath(path, gradientPaint(shader, color.alpha)) }
}

/** Compose dithers its paints; the widgets' gradients never were (solid colours do not dither). */
private fun gradientPaint(shader: Shader, alpha: Float): Paint = Paint().apply {
    this.shader = shader
    this.alpha = alpha
    nativePaint.isDither = false
}

/** A point in whole pixels. */
internal data class Point(val x: Int, val y: Int)

/** `Paint` stroke width 0: one pixel whatever the transformation. */
private val HAIRLINE = Stroke(Stroke.HairlineWidth)
