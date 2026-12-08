package lu.fisch.canze.androidauto

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.modern.GaugeGeometry
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.EcoColors
import lu.fisch.canze.ui.theme.modern.modernColorScheme

/**
 * Draws the image of an Android Auto pane ([AaImage]) into a square bitmap in the modern colours
 * (canvas export 4): the power gauge, the cell heatmap or the charging power plot. Templates allow no
 * custom drawing, so the app sends these as the pane image.
 */
object AaImageRenderer {
    /** The pane image of the canvas export, in pixels. */
    const val SIZE = 300

    fun render(image: AaImage, dark: Boolean, size: Int = SIZE): Bitmap {
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        val colors = Colors(dark)
        when (image) {
            is AaImage.Gauge -> gauge(canvas, size.toFloat(), image, colors)
            is AaImage.Heatmap -> heatmap(canvas, size.toFloat(), image.cells, colors)
            is AaImage.PowerPlot -> plot(canvas, size.toFloat(), image, colors)
        }
        return bitmap
    }

    /** The colours of the modern theme as ARGB ints. */
    private class Colors(dark: Boolean) {
        private val scheme = modernColorScheme(dark)
        val track = scheme.outlineVariant.toArgb()
        val text = scheme.onSurface.toArgb()
        val textVariant = scheme.onSurfaceVariant.toArgb()
        val primary = scheme.primary.toArgb()
        val eco = EcoColors.forDark(dark)
    }

    /** The ring with the instant power from zero, the disc tinted with the eco state, the speed in it. */
    private fun gauge(canvas: Canvas, size: Float, image: AaImage.Gauge, colors: Colors) {
        val stroke = size * RING_STROKE
        val radius = size / 2 - stroke
        val box = RectF(size / 2 - radius, size / 2 - radius, size / 2 + radius, size / 2 + radius)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        val track = GaugeGeometry.trackSpan
        canvas.drawArc(box, track.startAngle, track.sweepAngle, false, ring.apply { color = colors.track })
        val power = GaugeGeometry.powerArc(image.instantKw)
        if (power.sweepAngle != 0f) {
            val regen = (image.instantKw ?: 0.0) < 0
            canvas.drawArc(box, power.startAngle, power.sweepAngle, false, ring.apply { color = if (regen) colors.eco.regen.toArgb() else colors.primary })
        }
        if (image.eco != EcoState.NEUTRAL) {
            val disc = ColorUtils.setAlphaComponent(colors.eco.colorOf(image.eco, colors.eco.normal).toArgb(), DISC_ALPHA)
            canvas.drawCircle(size / 2, size / 2, radius - stroke, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = disc })
        }
        val speed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.text
            textSize = size * SPEED_TEXT
            textAlign = Paint.Align.CENTER
        }
        // the baseline a third of the text height below the centre: the digits sit in the middle
        canvas.drawText(image.speed, size / 2, size / 2 + speed.textSize / BASELINE_SHIFT, speed)
    }

    /** 12 cells a row, from the lowest (warm) to the highest voltage (blue); a cell without a value in the track colour. */
    private fun heatmap(canvas: Canvas, size: Float, cells: List<Double>, colors: Colors) {
        val values = cells.filter { it.isFinite() && it > 0 }
        val low = values.minOrNull() ?: 0.0
        val high = values.maxOrNull() ?: 0.0
        val rows = (cells.size + COLUMNS - 1) / COLUMNS
        val gap = size * CELL_GAP
        val cell = (size - gap * (COLUMNS + 1)) / COLUMNS
        val top = (size - rows * (cell + gap)) / 2
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        cells.forEachIndexed { i, value ->
            val x = gap + (i % COLUMNS) * (cell + gap)
            val y = top + (i / COLUMNS) * (cell + gap)
            paint.color = if (value.isFinite() && value > 0) {
                val fraction = if (high > low) ((value - low) / (high - low)).toFloat() else 0.5f
                ColorUtils.blendARGB(DataColors.heatLow.toArgb(), DataColors.heatHigh.toArgb(), fraction)
            } else {
                colors.track
            }
            canvas.drawRoundRect(x, y, x + cell, y + cell, cell * CELL_ROUND, cell * CELL_ROUND, paint)
        }
    }

    /** Power from 0 (at least 0 to 30 kW) over the window, a grid line every quarter, the line in the energy colour. */
    private fun plot(canvas: Canvas, size: Float, image: AaImage.PowerPlot, colors: Colors) {
        val top = (image.points.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(PLOT_MIN_KW)
        val grid = Paint().apply {
            color = colors.track
            strokeWidth = size * GRID
        }
        for (i in 0..GRID_LINES) {
            val y = size * i / GRID_LINES
            canvas.drawLine(0f, y, size, y, grid)
        }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.textVariant
            textSize = size * LABEL_TEXT
        }
        canvas.drawText("${top.toInt()} kW", size * LABEL_GAP, label.textSize, label)
        val path = Path()
        var started = false
        image.points.forEach { (time, kw) ->
            if (!kw.isFinite()) return@forEach
            val x = size * (1 - (image.nowMs - time).toFloat() / image.windowMs)
            val y = size * (1 - (kw / top).toFloat().coerceIn(0f, 1f))
            if (x < 0f) return@forEach
            if (started) path.lineTo(x, y) else path.moveTo(x, y)
            started = true
        }
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = size * LINE
                strokeJoin = Paint.Join.ROUND
                color = DataColors.energyIn.toArgb()
            },
        )
    }

    private const val RING_STROKE = 0.07f
    private const val DISC_ALPHA = 90
    private const val SPEED_TEXT = 0.28f
    private const val BASELINE_SHIFT = 3
    private const val COLUMNS = 12
    private const val CELL_GAP = 0.01f
    private const val CELL_ROUND = 0.2f
    private const val PLOT_MIN_KW = 30.0
    private const val GRID_LINES = 4
    private const val GRID = 0.004f
    private const val LINE = 0.012f
    private const val LABEL_TEXT = 0.06f
    private const val LABEL_GAP = 0.02f
}
