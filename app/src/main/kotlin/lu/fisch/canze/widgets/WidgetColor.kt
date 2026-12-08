package lu.fisch.canze.widgets

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * The colours of the widget attributes and colour ranges (formerly `lu.fisch.awt.Color.decode`).
 * Colours are never looked up by name: specs take [Color]s, colour ranges take the hex text of
 * [toWidgetHex].
 */
object WidgetColor {
    /** An undecodable colour. */
    val INVALID = Color(red = 0xFF, green = 0x00, blue = 0xFF)

    /**
     * `#rrggbb`, `#aarrggbb`, `0x…` and decimal values, as `Long.decode` reads them. A value below
     * 0x1000000 is opaque. Anything else, `@color/name` and `?android:attr/name` included, is
     * [INVALID]: those were resource and theme lookups by name, which are gone.
     */
    fun decode(value: String): Color = try {
        fromLong(java.lang.Long.decode(value))
    } catch (_: NumberFormatException) {
        INVALID
    }

    /** A decoded number as colour: without an alpha byte it is opaque. */
    fun fromLong(value: Long): Color = if (value < OPAQUE_LIMIT) {
        Color(red = value.byte(RED_SHIFT), green = value.byte(GREEN_SHIFT), blue = value.byte(0))
    } else {
        Color(red = value.byte(RED_SHIFT), green = value.byte(GREEN_SHIFT), blue = value.byte(0), alpha = value.byte(ALPHA_SHIFT))
    }

    private fun Long.byte(shift: Int): Int = ((this shr shift) and BYTE_MASK).toInt()

    private const val OPAQUE_LIMIT = 0x1000000L
    private const val BYTE_MASK = 0xFFL
    private const val ALPHA_SHIFT = 24
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8
}

/** The `#aarrggbb` text [WidgetColor.decode] reads back as this colour (for colour ranges of a spec). */
fun Color.toWidgetHex(): String = "#" + toArgb().toUInt().toString(HEX_RADIX).padStart(ARGB_HEX_DIGITS, '0')

private const val HEX_RADIX = 16
private const val ARGB_HEX_DIGITS = 8
