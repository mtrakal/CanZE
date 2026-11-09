package lu.fisch.canze.ui.components.widgets

import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

/**
 * Text bounds as the widgets measure them (`Paint.getTextBounds`, whole pixels), so the geometry can
 * be computed and tested without a canvas. Sizes are pixels, as the widgets always used them.
 */
interface TextMetrics {
    fun width(text: String, size: Float): Int

    /** The height of [text]; an empty text measures as "O". */
    fun height(text: String, size: Float): Int
}

/**
 * The platform text of the widgets: measured and drawn with an Android [Paint] in the default
 * typeface, so the texts keep their exact metrics and baseline (the widgets place text by its
 * bounds, which `TextMeasurer` does not give).
 */
internal class WidgetTextPaint : TextMetrics {
    private val measurePaint = Paint()
    private val drawPaint = Paint().apply { isAntiAlias = true }
    private val bounds = Rect()

    override fun width(text: String, size: Float): Int = bounds(text, size).width()

    override fun height(text: String, size: Float): Int = bounds(text.ifEmpty { "O" }, size).height()

    private fun bounds(text: String, size: Float): Rect {
        measurePaint.textSize = size
        measurePaint.getTextBounds(text, 0, text.length, bounds)
        return bounds
    }

    /** Draws [text] with its baseline starting at ([x], [y]). */
    fun draw(scope: DrawScope, text: String, x: Float, y: Float, size: Float, color: Color) {
        drawPaint.textSize = size
        drawPaint.color = color.toArgb()
        scope.drawContext.canvas.nativeCanvas.drawText(text, x, y, drawPaint)
    }
}
