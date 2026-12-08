package lu.fisch.canze.ui.components.widgets

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import lu.fisch.canze.classes.ColorRanges
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.Bar
import lu.fisch.canze.widgets.Drawable

/** A bar filled in red (or the gradient of its colour ranges), its value in the middle. */
internal fun DrawScope.drawBar(bar: Bar, env: WidgetDrawEnv) {
    val x = bar.x
    val y = bar.y
    val width = bar.width
    val height = bar.height
    strokeRect(Color.Black, x, y, width, height)
    val barWidth = BarGeometry.barWidth(width, bar.min, bar.max, bar.title, env.text, bar.majorTicks)
    val fill = BarGeometry.fill(bar.value, bar.min, bar.max, y, height, bar.isInverted)
    strokeRect(Color.Black, x + width - barWidth, y, barWidth, height)

    val sid = bar.sids.firstOrNull()
    val gradient = if (bar.options.getOption(sid)?.contains("gradient") == true) {
        verticalGradient(bar.colorRanges, sid, bar.min, bar.max, bottom = height - 1, top = 0)
    } else {
        null
    }
    if (gradient == null) {
        fillRect(env.palette.red, x + 1 + width - barWidth, fill.top, barWidth - 2, fill.height)
    } else {
        fillRect(gradient, x + 1 + width - barWidth, fill.top, barWidth - 2, fill.height)
    }
    drawBarTicks(bar, barWidth, env)

    if (bar.isShowValue) {
        drawBarValue(bar.valueText().orEmpty(), bar, barWidth, env, Color.Black, centred = true)
    }
    drawBarTitle(bar, env, below = BAR_TITLE_BELOW)
}

/**
 * The colour ranges of [sid] as a gradient from [bottom] (the minimum) to [top]; null when they are
 * not a gradient (fewer than two colours: the platform shader would throw).
 */
internal fun verticalGradient(ranges: ColorRanges, sid: String?, min: Int, max: Int, bottom: Int, top: Int): Shader? {
    val colors = ranges.getColors(sid)
    val spacings = ranges.getSpacings(sid, min, max)
    if (colors.size != spacings.size || colors.size < 2) return null
    return LinearGradientShader(Offset(0f, bottom.toFloat()), Offset(0f, top.toFloat()), colors, spacings.toList(), TileMode.Repeated)
}

/** The scale of a bar in dark grey, the major ticks continued as white lines across the bar. */
internal fun DrawScope.drawBarTicks(widget: Drawable, barWidth: Int, env: WidgetDrawEnv) {
    val minorTicks = widget.minorTicks
    val majorTicks = widget.majorTicks
    if (minorTicks <= 0 && majorTicks <= 0) return
    val x = widget.x
    val y = widget.y
    val height = widget.height
    val right = x + widget.width
    val scaleX = right - barWidth
    val color = env.palette.grayDark
    for (tick in WidgetScale.vertical(minorTicks, majorTicks, widget.min, widget.max, height.toDouble())) {
        val ay = y + tick.position
        if (minorTicks > 0) line(color, scaleX - WidgetScale.MINOR_TICK, ay.toInt(), scaleX, ay.toInt())
        val major = tick.majorIndex ?: continue
        if (majorTicks > 0) {
            line(color, scaleX - WidgetScale.MAJOR_TICK, ay.toInt(), scaleX, ay.toInt())
            if (ay != (y + height).toDouble() && tick.position.toInt() != 0) line(Color.White, scaleX + 1, ay.toInt(), right - 1, ay.toInt())
        }
        if (widget.isShowLabels) {
            val text = (widget.min + major * majorTicks).toString()
            val tw = env.text.width(text, SCALE_SIZE)
            val origin = WidgetScale.labelOrigin(tw, env.text.height(text, SCALE_SIZE), scaleX, y, tick.position, height)
            env.text.draw(this, text, origin.x.toFloat(), origin.y.toFloat(), SCALE_SIZE, color)
        }
    }
}

/** The value in the middle of the bar; [centred] also vertically, else with its baseline there. */
internal fun DrawScope.drawBarValue(text: String, widget: Drawable, barWidth: Int, env: WidgetDrawEnv, color: Color, centred: Boolean) {
    val size = BarGeometry.valueSize(widget.width)
    val tw = env.text.width(text, size)
    val th = env.text.height(text, size)
    val tx = widget.x + widget.width - barWidth / 2 - tw / 2
    val ty = widget.y + widget.height / 2 + if (centred) th / 2 else 0
    env.text.draw(this, text, tx.toFloat(), ty.toFloat(), size, color)
}

/** The title turned by -90° along the left edge, reading upwards from the bottom left corner. */
internal fun DrawScope.drawBarTitle(widget: Drawable, env: WidgetDrawEnv, below: Int) {
    val title = widget.title
    if (title.isEmpty()) return
    val th = env.text.height(title, BarGeometry.TITLE_SIZE)
    val tx = widget.x
    val ty = widget.y + widget.height
    rotate(-RIGHT_ANGLE, Offset(tx.toFloat(), ty.toFloat())) {
        env.text.draw(this, title, (tx + TITLE_INSET).toFloat(), (ty + th + below).toFloat(), BarGeometry.TITLE_SIZE, widget.titleColor)
    }
}

private const val RIGHT_ANGLE = 90f
private const val TITLE_INSET = 4

/** The title of a [Bar] sits 2 px lower than its height. */
private const val BAR_TITLE_BELOW = 2

@PreviewAll
@Composable
private fun BarPreview() = CanzePreview {
    val bar = Bar().apply {
        title = "Power (kW)"
        min = -20
        max = 60
        majorTicks = 20
        minorTicks = 10
        titleColor = CanzeTheme.colors.widgetForeground
        onFieldUpdateEvent(previewField(decimals = 1, value = 35.0))
    }
    WidgetPreviewCanvas(bar, Modifier.fillMaxWidth().height(CanzeTheme.dimens.appBarHeight * 5))
}
