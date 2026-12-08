package lu.fisch.canze.ui.components.widgets

import kotlin.math.roundToInt

/** Monospaced text: every character [charWidth] × size wide, [height] × size high (empty: one "O"). */
class FakeTextMetrics(private val charWidth: Double = 0.5, private val height: Double = 0.7) : TextMetrics {
    override fun width(text: String, size: Float): Int = (text.length * charWidth * size).roundToInt()

    override fun height(text: String, size: Float): Int = (height * size).roundToInt()
}
