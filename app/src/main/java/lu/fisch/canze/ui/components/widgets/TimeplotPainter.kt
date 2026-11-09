package lu.fisch.canze.ui.components.widgets

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Locale
import lu.fisch.canze.classes.TimePoint
import lu.fisch.canze.classes.trimControlChars
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.Timeplot

/**
 * Values over time: up to three fields (red, blue, green or their colour ranges), the value scale
 * on the left, an optional second one on the right, a time axis, the title and the latest values.
 */
internal fun DrawScope.drawTimeplot(plot: Timeplot, env: WidgetDrawEnv, nowMillis: Long = env.nowMillis()) {
    fillRect(plot.background, plot.x, plot.y, plot.width, plot.height)
    strokeRect(plot.foreground, plot.x, plot.y, plot.width, plot.height)

    val timeText = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(nowMillis)
    val labelSize = if (plot.isShowLabels) SCALE_LABEL_SIZE.toPx() else SCALE_SIZE
    val layout = TimeplotGeometry.layout(
        plot.width, plot.height, plot.min, plot.max, plot.minAlt, plot.maxAlt, timeText, env.text, plot.majorTicks, labelSize,
    )
    val scale = TimeplotGeometry.scale(plot.minorTicks, plot.majorTicks, plot.min, plot.max, plot.minAlt, plot.maxAlt, layout.graphHeight)
    val labelsDrawn = drawTimeplotScale(plot, layout, scale, env)
    // the time axis keeps the text size of the scale labels
    val axisSize = if (labelsDrawn) SCALE_LABEL_SIZE.toPx() else SCALE_SIZE

    val interval = SECONDS_PER_MINUTE / plot.timeScale
    val sids = plot.sids
    val gridStart = TimeplotGeometry.gridStart(sids.map { plot.pointsOrNull(it) }, plot.isBackward, nowMillis / MILLIS)
    val forwardGrid = !plot.isBackward && gridStart.complete
    for (x in TimeplotGeometry.timeLines(gridStart.seconds, interval, plot.width, layout.graphWidth, layout.altSpace, forwardGrid)) {
        line(plot.intermediate, x, 1, x, layout.graphHeight + GRID_BELOW)
    }

    val frame = PlotFrame(
        plot.x, plot.y, plot.width, layout.graphWidth, layout.altSpace, layout.graphHeight,
        plot.min, plot.max, plot.minAlt, scale.realMaxAlt, plot.timeScale,
    )
    sids.forEachIndexed { s, sid ->
        val points = plot.points(sid)
        strokeRect(plot.foreground, frame.left, plot.y, layout.graphWidth, layout.graphHeight)
        if (points.isNotEmpty()) drawSeries(plot, s, sid, points, frame, gridStart.seconds, env)
    }

    // clean below the graph
    fillRect(plot.background, plot.width - layout.graphWidth - 2, layout.graphHeight + 1, layout.graphWidth + 1, plot.height - layout.graphHeight - 2)
    if (plot.hasSeries) drawTimeAxis(plot, layout, gridStart.seconds, axisSize, nowMillis, env)

    val title = plot.title
    if (title.isNotEmpty()) drawTimeplotTitle(plot, layout, env)
    if (plot.isShowValue) drawTimeplotValues(plot, layout, env)
    strokeRect(plot.foreground, plot.x, plot.y, plot.width, plot.height)
}

/** The value scale (and the second one); true when a label was drawn (it changes the text size of the time axis). */
private fun DrawScope.drawTimeplotScale(plot: Timeplot, layout: TimeplotGeometry.Layout, scale: TimeplotGeometry.Scale, env: WidgetDrawEnv): Boolean {
    val right = plot.x + plot.width
    val altSpace = layout.altSpace
    val scaleX = right - layout.graphWidth - altSpace
    val altX = right - altSpace
    val labelSize = SCALE_LABEL_SIZE.toPx()
    var labelsDrawn = false
    for (tick in scale.ticks) {
        val ay = (plot.y + tick.position).toInt()
        if (plot.minorTicks > 0) {
            line(plot.foreground, scaleX - WidgetScale.MINOR_TICK, ay, scaleX, ay)
            if (altSpace != 0) line(plot.foreground, altX, ay, altX + WidgetScale.MINOR_TICK, ay)
        }
        val major = tick.majorIndex ?: continue
        if (plot.majorTicks > 0) {
            line(plot.intermediate, scaleX - WidgetScale.MAJOR_TICK, ay, altX + if (altSpace != 0) WidgetScale.MAJOR_TICK else 0, ay)
            line(plot.foreground, scaleX - WidgetScale.MAJOR_TICK, ay, scaleX, ay)
            if (altSpace != 0) line(plot.foreground, altX, ay, altX + WidgetScale.MAJOR_TICK, ay)
        }
        if (plot.isShowLabels) {
            labelsDrawn = true
            val text = (plot.min + major * plot.majorTicks).toString()
            val tw = env.text.width(text, labelSize)
            val origin = WidgetScale.labelOrigin(tw, env.text.height(text, labelSize), scaleX, plot.y, tick.position, layout.graphHeight)
            env.text.draw(this, text, origin.x.toFloat(), origin.y.toFloat(), labelSize, plot.foreground)
            if (altSpace != 0) {
                val altText = (plot.minAlt + major * scale.altStep).toString()
                val baseline = WidgetScale.labelBaseline(env.text.height(altText, labelSize), plot.y, tick.position, layout.graphHeight)
                env.text.draw(this, altText, (altX + WidgetScale.LABEL_GAP).toFloat(), baseline.toFloat(), labelSize, plot.foreground)
            }
        }
    }
    return labelsDrawn
}

/** The points of field [s]: its frame, dots, lines and areas. */
private fun DrawScope.drawSeries(
    plot: Timeplot,
    s: Int,
    sid: String?,
    points: List<TimePoint?>,
    frame: PlotFrame,
    startSeconds: Long,
    env: WidgetDrawEnv,
) {
    val options = SeriesOptions(plot.options.getOption(sid))
    val seriesColor = seriesColor(s, env)
    val marks = TimeplotMarks.marks(points, options, frame, startSeconds, plot.isBackward) { plot.colorRanges.getColor(sid, it, seriesColor) }
    val gradient by lazy { verticalGradient(plot.colorRanges, sid, plot.min, plot.max, bottom = frame.graphHeight, top = 0) }
    for (mark in marks) {
        when (mark) {
            is PlotMark.Dot -> fillOval(mark.color, mark.x, mark.y, TimeplotMarks.DOT_SIZE, TimeplotMarks.DOT_SIZE)
            is PlotMark.Line -> line(mark.color, mark.segment)
            is PlotMark.Area -> fillPolygon(mark.color, mark.points, if (mark.gradient) gradient else null)
        }
    }
}

/** Short ticks every minute (per time scale), every 5th long and labelled with its time. */
private fun DrawScope.drawTimeAxis(plot: Timeplot, layout: TimeplotGeometry.Layout, gridStart: Long, size: Float, nowMillis: Long, env: WidgetDrawEnv) {
    val interval = SECONDS_PER_MINUTE / plot.timeScale
    val backward = plot.isBackward
    val axisStart = TimeplotGeometry.axisStart(plot.sids.map { plot.pointsOrNull(it) }, backward, nowMillis)
    val format = SimpleDateFormat("HH:mm", Locale.getDefault())
    val bottom = layout.graphHeight
    TimeplotGeometry.timeLines(gridStart, interval, plot.width, layout.graphWidth, layout.altSpace, forward = !backward).forEachIndexed { c, x ->
        if (TimeplotGeometry.isLabelledAxisLine(c, plot.timeScale)) {
            line(plot.foreground, x, bottom, x, bottom + AXIS_LONG_TICK)
            val date = format.format(TimeplotGeometry.axisTime(axisStart, interval, plot.timeScale, c, backward))
            val tx = x - env.text.width(date, size) - AXIS_LABEL_GAP
            env.text.draw(this, date, tx.toFloat(), (plot.height - AXIS_LABEL_BOTTOM).toFloat(), size, plot.foreground)
        } else {
            line(plot.foreground, x, bottom, x, bottom + AXIS_SHORT_TICK)
        }
    }
}

/** The title parts in the colours of their fields, separated by " / " in the title colour. */
private fun DrawScope.drawTimeplotTitle(plot: Timeplot, layout: TimeplotGeometry.Layout, env: WidgetDrawEnv) {
    val size = (if (env.screenLandscape) TITLE_SIZE_LANDSCAPE else TITLE_SIZE).toPx()
    val parts = plot.titleParts()
    var tx = plot.x + plot.width - layout.graphWidth + TITLE_INSET - layout.altSpace
    val ty = plot.y + env.text.height(plot.title, size) + PlotterGeometry.TEXT_SPACING
    val sids = plot.sids
    sids.forEachIndexed { s, sid ->
        val points = plot.pointsOrNull(sid) ?: return@forEachIndexed
        if (s < parts.size) {
            val part = parts[s].trimControlChars()
            env.text.draw(this, part, tx.toFloat(), ty.toFloat(), size, latestColor(plot, s, sid, points, env))
            tx += env.text.width(part, size)
        }
        if (s < sids.size - 1) {
            env.text.draw(this, TITLE_SEPARATOR, tx.toFloat(), ty.toFloat(), size, plot.titleColor)
            // " / " measures without its trailing space
            tx += env.text.width(TITLE_SEPARATOR_WIDTH, size)
        }
    }
}

/** The latest value of each field at the top right, one below the other. */
private fun DrawScope.drawTimeplotValues(plot: Timeplot, layout: TimeplotGeometry.Layout, env: WidgetDrawEnv) {
    val size = (if (env.screenLandscape) VALUE_SIZE_LANDSCAPE else VALUE_SIZE).toPx()
    val tx = plot.x + plot.width - PlotterGeometry.TEXT_INSET - layout.altSpace
    val dy = env.text.height("Ip", size) + PlotterGeometry.TEXT_SPACING
    var ty = plot.y
    plot.sids.forEachIndexed { s, sid ->
        val points = plot.pointsOrNull(sid) ?: return@forEachIndexed
        val text = plot.valueText(sid)
        ty += dy
        env.text.draw(this, text, (tx - env.text.width(text, size)).toFloat(), ty.toFloat(), size, latestColor(plot, s, sid, points, env))
    }
}

/** The colour of field [s] at its latest value. */
private fun latestColor(plot: Timeplot, s: Int, sid: String?, points: List<TimePoint?>, env: WidgetDrawEnv): Color {
    val latest = points.lastOrNull() ?: return seriesColor(s, env)
    return plot.colorRanges.getColor(sid, latest.value, seriesColor(s, env))
}

/** The colour of the [s]th field: Renault red, blue, then dark green. */
private fun seriesColor(s: Int, env: WidgetDrawEnv): Color = when (s) {
    0 -> env.palette.renaultRed
    1 -> env.palette.blue
    else -> env.palette.greenDark
}

private const val SECONDS_PER_MINUTE = 60
private const val MILLIS = 1000L
private const val GRID_BELOW = 5
private const val AXIS_LONG_TICK = 10
private const val AXIS_SHORT_TICK = 3
private const val AXIS_LABEL_GAP = 4
private const val AXIS_LABEL_BOTTOM = 2
private const val TITLE_INSET = 8
private const val TITLE_SEPARATOR = " / "
private const val TITLE_SEPARATOR_WIDTH = " /-"
private val SCALE_LABEL_SIZE = 8.dp
private val TITLE_SIZE = 10.dp
private val TITLE_SIZE_LANDSCAPE = 14.dp
private val VALUE_SIZE = 18.dp
private val VALUE_SIZE_LANDSCAPE = 22.dp

@PreviewAll
@Composable
private fun TimeplotPreview() = CanzePreview {
    val now = System.currentTimeMillis()
    val plot = Timeplot().apply {
        title = "SOC real / user (%)"
        max = 120
        majorTicks = 10
        minorTicks = 5
        foreground = CanzeTheme.colors.widgetForeground
        background = CanzeTheme.colors.widgetBackground
        intermediate = CanzeTheme.colors.widgetGrid
        addField("real")
        addField("user")
        replaceValues(
            hashMapOf(
                "real" to ArrayList((0..20).map { TimePoint(now - (20 - it) * 60_000L, 60.0 + it) }),
                "user" to ArrayList((0..20).map { TimePoint(now - (20 - it) * 60_000L, 55.0 + it) }),
            ),
        )
    }
    WidgetPreviewCanvas(plot, Modifier.fillMaxWidth().height(CanzeTheme.dimens.appBarHeight * 4))
}
