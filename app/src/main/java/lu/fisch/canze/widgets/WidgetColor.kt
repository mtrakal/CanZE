package lu.fisch.canze.widgets

import android.util.TypedValue
import androidx.compose.ui.graphics.Color
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.classes.Crashlytics

/** The colours of the widget attributes and colour ranges (formerly `lu.fisch.awt.Color.decode`). */
object WidgetColor {
    /** An undecodable colour. */
    val INVALID = Color(red = 0xFF, green = 0x00, blue = 0xFF)

    /**
     * `#rrggbb`, `#aarrggbb`, `0x…` and decimal values, `@color/name` resources and `?android:attr/name`
     * theme attributes (of the topmost activity). A value below 0x1000000 is opaque.
     */
    fun decode(value: String): Color = try {
        when {
            value.startsWith("@") -> resourceColor(value)?.let(::fromLong) ?: INVALID
            value.startsWith("?") -> themeColor(value.substring(value.lastIndexOf('/') + 1))?.let(::fromLong) ?: INVALID
            else -> fromLong(java.lang.Long.decode(value))
        }
    } catch (_: NumberFormatException) {
        INVALID
    }

    /** The value of a `@color/…` resource: its id in colors.xml, its value as a string. */
    private fun resourceColor(name: String): Long? {
        val context = CanZeApplication.container.appContext ?: return null
        val id = context.resources.getIdentifier(name, "color", context.packageName)
        return java.lang.Long.decode(MainActivity.getStringSingle(id))
    }

    /** A decoded number as colour: without an alpha byte it is opaque. */
    fun fromLong(value: Long): Color = if (value < OPAQUE_LIMIT) {
        Color(red = value.byte(RED_SHIFT), green = value.byte(GREEN_SHIFT), blue = value.byte(0))
    } else {
        Color(red = value.byte(RED_SHIFT), green = value.byte(GREEN_SHIFT), blue = value.byte(0), alpha = value.byte(ALPHA_SHIFT))
    }

    /** The value of a theme attribute (dynamic: the theme of the topmost activity), null without a theme. */
    private fun themeColor(attribute: String): Long? {
        val theme = CanZeApplication.container.activeTheme?.localTheme ?: return null
        val value = TypedValue()
        theme.resolveAttribute(attributeId(attribute), value, true)
        return value.data.toLong()
    }

    /** The id of an `android.R.attr`, by reflection. */
    private fun attributeId(name: String): Int = try {
        android.R.attr::class.java.getDeclaredField(name).getInt(null)
    } catch (e: ReflectiveOperationException) {
        Crashlytics.logException(e)
        -1
    }

    private fun Long.byte(shift: Int): Int = ((this shr shift) and BYTE_MASK).toInt()

    private const val OPAQUE_LIMIT = 0x1000000L
    private const val BYTE_MASK = 0xFFL
    private const val ALPHA_SHIFT = 24
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8
}
