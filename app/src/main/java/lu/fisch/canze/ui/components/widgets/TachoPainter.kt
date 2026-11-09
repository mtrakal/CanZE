package lu.fisch.canze.ui.components.widgets

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.Drawable
import lu.fisch.canze.widgets.Tacho

/** A dial in the intermediate colour, the needle, the value under the hub and the title at the bottom. */
internal fun DrawScope.drawTacho(tacho: Tacho, env: WidgetDrawEnv) {
    val x = tacho.x
    val y = tacho.y
    val width = tacho.width
    val height = tacho.height
    fillRect(tacho.background, x, y, width, height)
    // the border twice, as before (a hairline drawn twice is darker)
    strokeRect(tacho.foreground, x, y, width, height)
    val dial = DialGeometry(tacho.angle, tacho.padding, x, y, width, height)
    strokeRect(tacho.foreground, x, y, width, height)

    dial.arc().forEach { line(tacho.intermediate, it) }
    drawDialTicks(tacho, dial, env, tacho.intermediate)
    fillPolygon(env.palette.red, dial.needle(dial.needleRotation(tacho.value, tacho.min, tacho.max)))

    val value = tacho.valueText()
    val showsValue = tacho.isShowValue && value != null
    if (showsValue) drawDialValue(value, dial, env, VALUE_SIZE.toPx(), tacho.background, tacho.foreground)

    val title = tacho.title
    if (title.isNotEmpty()) {
        val size = TITLE_SIZE.toPx()
        val tx = x + width / 2 - env.text.width(title, size) / 2
        // the title keeps the last colour drawn: the value's, else the needle's
        env.text.draw(this, title, tx.toFloat(), (y + height - TITLE_BOTTOM).toFloat(), size, if (showsValue) tacho.foreground else env.palette.red)
    }
}

/** The minor and major ticks and labels from the minimum (left) to the maximum (right). */
private fun DrawScope.drawDialTicks(tacho: Tacho, dial: DialGeometry, env: WidgetDrawEnv, color: Color) {
    val minorTicks = tacho.minorTicks
    val majorTicks = tacho.majorTicks
    if (minorTicks <= 0 && majorTicks <= 0) return
    // integer division of the range, as before
    val accel = dial.dist / ((tacho.max - tacho.min) / WidgetScale.tickUnit(minorTicks, majorTicks))
    val end = dial.rightEnd.toInt() - accel
    val ticks = WidgetScale.ticks(minorTicks, majorTicks, dial.leftEnd, -accel) { it > end }
    drawDialTicks(tacho, dial, env, color, ticks, labelStep = majorTicks, firstLabel = tacho.min)
}

/** Ticks and labels of a dial scale. */
internal fun DrawScope.drawDialTicks(
    widget: Drawable,
    dial: DialGeometry,
    env: WidgetDrawEnv,
    color: Color,
    ticks: List<ScaleTick>,
    labelStep: Int,
    firstLabel: Int,
) {
    for (tick in ticks) {
        if (widget.minorTicks > 0) line(color, dial.tick(tick.position, DialGeometry.MINOR_TICK))
        val major = tick.majorIndex ?: continue
        if (widget.majorTicks > 0) line(color, dial.tick(tick.position, DialGeometry.MAJOR_TICK))
        if (widget.isShowLabels) {
            val text = (firstLabel + major * labelStep).toString()
            val origin = dial.labelOrigin(tick.position, env.text.width(text, SCALE_SIZE), env.text.height(text, SCALE_SIZE))
            env.text.draw(this, text, origin.x.toFloat(), origin.y.toFloat(), SCALE_SIZE, color)
        }
    }
}

/** The value under the hub on a box of [boxColor]. */
internal fun DrawScope.drawDialValue(text: String, dial: DialGeometry, env: WidgetDrawEnv, size: Float, boxColor: Color, color: Color) {
    val tw = env.text.width(text, size)
    val th = env.text.height(text, size)
    val tx = dial.center.x - tw / 2 - VALUE_BOX_SHIFT
    val ty = dial.center.y + th
    fillRect(boxColor, tx - 1, ty - th, tw + VALUE_BOX_GROW, th + VALUE_BOX_BELOW)
    env.text.draw(this, text, tx.toFloat(), ty.toFloat(), size, color)
}

internal fun DrawScope.line(color: Color, segment: Segment) = line(color, segment.x1, segment.y1, segment.x2, segment.y2)

/** Scale labels of the dials, bars and graphs (px, the `Paint` default). */
internal const val SCALE_SIZE = 12f

/** Distance of a bottom title's baseline from the bottom. */
internal const val TITLE_BOTTOM = 8

private const val VALUE_BOX_SHIFT = 3
private const val VALUE_BOX_GROW = 7
private const val VALUE_BOX_BELOW = 5
private val VALUE_SIZE = 22.dp
private val TITLE_SIZE = 14.dp

@PreviewAll
@Composable
private fun TachoPreview() = CanzePreview {
    val tacho = Tacho().apply {
        title = "Speed (km/h)"
        max = 140
        majorTicks = 20
        minorTicks = 10
        foreground = CanzeTheme.colors.widgetForeground
        background = CanzeTheme.colors.widgetBackground
        intermediate = CanzeTheme.colors.widgetForeground
        onFieldUpdateEvent(previewField(decimals = 0, value = 87.0))
    }
    WidgetPreviewCanvas(tacho, Modifier.fillMaxWidth().height(CanzeTheme.dimens.appBarHeight * 5))
}
