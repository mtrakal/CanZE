package lu.fisch.canze.widgets

import android.content.Context
import android.util.AttributeSet
import androidx.compose.ui.graphics.Color
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.classes.ColorRanges
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.classes.Intervals
import lu.fisch.canze.classes.Options
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.interfaces.DrawSurfaceInterface

/**
 * The `custom:*` attributes of a `WidgetView` (see `res/values/attr.xml`), so a widget can be
 * built from XML ([fromAttributes]) or from code (Compose screens). Values are kept as the XML
 * strings: axis values may hold per-car alternatives (`"0,16:20"`), colours theme references.
 */
data class WidgetSpec(
    /** Tacho, Kompass, Bar, BatteryBar, Plotter, Label, Timeplot or BarGraph. */
    val widget: String,
    val fieldSID: String? = null,
    val text: String? = null,
    val axisMinY: String? = null,
    val axisMaxY: String? = null,
    val majorTicks: String? = null,
    val minorTicks: String? = null,
    val axisMinYAlt: String? = null,
    val axisMaxYAlt: String? = null,
    val showLabels: Boolean = true,
    val showValue: Boolean = true,
    val isInverted: Boolean = false,
    val colorRanges: String? = null,
    val intervals: String? = null,
    val options: String? = null,
    val foregroundColor: String? = null,
    val backgroundColor: String? = null,
    val intermediateColor: String? = null,
    val titleColor: String? = null,
    val timeScale: Int = 1,
) {
    companion object {
        /** The widget classes in the order of the `widget` enum in `attr.xml`. */
        val WIDGETS = arrayOf("Tacho", "Kompass", "Bar", "BatteryBar", "Plotter", "Label", "Timeplot", "BarGraph")

        /** The spec of a `WidgetView` in a layout; null if the widget index is unknown. */
        fun fromAttributes(context: Context, attrs: AttributeSet): WidgetSpec? {
            val a = context.theme.obtainStyledAttributes(attrs, R.styleable.WidgetView, 0, 0)
            try {
                val index = a.getInt(R.styleable.WidgetView_widget, 0)
                if (index >= WIDGETS.size) {
                    AppLog.w("WidgetView: init: WidgetIndex $index is wrong!? Not registered in <WidgetView>?")
                    return null
                }
                return WidgetSpec(
                    widget = WIDGETS[index],
                    fieldSID = a.getString(R.styleable.WidgetView_fieldSID),
                    text = a.getString(R.styleable.WidgetView_text),
                    axisMinY = a.getString(R.styleable.WidgetView_axisMinY),
                    axisMaxY = a.getString(R.styleable.WidgetView_axisMaxY),
                    majorTicks = a.getString(R.styleable.WidgetView_majorTicks),
                    minorTicks = a.getString(R.styleable.WidgetView_minorTicks),
                    axisMinYAlt = a.getString(R.styleable.WidgetView_axisMinYAlt),
                    axisMaxYAlt = a.getString(R.styleable.WidgetView_axisMaxYAlt),
                    showLabels = a.getBoolean(R.styleable.WidgetView_showLabels, true),
                    showValue = a.getBoolean(R.styleable.WidgetView_showValue, true),
                    isInverted = a.getBoolean(R.styleable.WidgetView_isInverted, false),
                    colorRanges = a.getString(R.styleable.WidgetView_colorRanges),
                    intervals = a.getString(R.styleable.WidgetView_intervals),
                    options = a.getString(R.styleable.WidgetView_options),
                    foregroundColor = a.getString(R.styleable.WidgetView_foregroundColor),
                    backgroundColor = a.getString(R.styleable.WidgetView_backgroundColor),
                    intermediateColor = a.getString(R.styleable.WidgetView_intermediateColor),
                    titleColor = a.getString(R.styleable.WidgetView_titleColor),
                    timeScale = a.getInt(R.styleable.WidgetView_timeScale, 1),
                )
            } finally {
                a.recycle()
            }
        }
    }
}

/**
 * Builds the [Drawable] of a [WidgetSpec] and registers its fields with the device and as field
 * listeners: the former `WidgetView.init`, unchanged (also when an attribute is missing: the
 * configuration stops there, as before).
 */
object WidgetFactory {

    /** The registered field SIDs of a built widget, to unregister them later. */
    class Built(val drawable: Drawable, val fieldSid: String?)

    fun create(spec: WidgetSpec, surface: DrawSurfaceInterface, decodeColor: (String) -> Color = WidgetColor::decode): Built? {
        val d: Drawable
        try {
            d = Class.forName("lu.fisch.canze.widgets." + spec.widget).getConstructor().newInstance() as Drawable
        } catch (e: Exception) {
            Crashlytics.logException(e)
            return null
        }
        d.drawSurface = surface
        // as WidgetView.fieldSID: stays "" if the configuration stops before the fields
        var fieldSid: String? = ""
        try {
            d.min = carValue(spec.axisMinY!!)
            d.max = carValue(spec.axisMaxY!!)
            d.majorTicks = carValue(spec.majorTicks!!)
            d.minorTicks = carValue(spec.minorTicks!!)
            d.title = spec.text ?: ""
            d.isShowLabels = spec.showLabels
            d.isShowValue = spec.showValue
            d.isInverted = spec.isInverted
            val colorRangesJson = spec.colorRanges
            if (colorRangesJson != null && colorRangesJson.isNotBlank()) d.colorRanges = ColorRanges(colorRangesJson.replace("'", "\""))
            spec.foregroundColor?.takeIf { it.isNotEmpty() }?.let { d.foreground = decodeColor(it) }
            spec.backgroundColor?.takeIf { it.isNotEmpty() }?.let { d.background = decodeColor(it) }
            spec.intermediateColor?.takeIf { it.isNotEmpty() }?.let { d.intermediate = decodeColor(it) }
            spec.titleColor?.takeIf { it.isNotEmpty() }?.let { d.titleColor = decodeColor(it) }
            val intervalJson = spec.intervals
            if (intervalJson != null && intervalJson.isNotBlank()) d.intervals = Intervals(intervalJson.replace("'", "\""))
            val optionsJson = spec.options
            if (optionsJson != null && optionsJson.isNotBlank()) d.options = Options(optionsJson.replace("'", "\""))
            spec.axisMinYAlt?.takeIf { it.isNotBlank() }?.let { d.minAlt = carValue(it) }
            spec.axisMaxYAlt?.takeIf { it.isNotBlank() }?.let { d.maxAlt = carValue(it) }
            d.timeScale = spec.timeScale
            fieldSid = spec.fieldSID
            registerFields(d, fieldSid)
            if (MainActivity.milesMode) d.title = d.title.replace("km", "mi")
        } catch (e: Exception) {
            Crashlytics.logException(e)
        }
        return Built(d, fieldSid)
    }

    /** Removes the drawable as listener of its fields (the screen is gone). */
    fun freeListeners(built: Built) {
        val sids = built.fieldSid ?: return
        for (sid in sids.splitList()) {
            MainActivity.fields.getBySID(sid)?.removeListener(built.drawable)
        }
    }

    private fun registerFields(d: Drawable, fieldSid: String?) {
        if (fieldSid == null || fieldSid == "") return
        for (sid in fieldSid.splitList()) {
            val field = MainActivity.fields.getBySID(sid)
            if (field == null) {
                MainActivity.toast(
                    MainActivity.TOAST_NONE.toInt(),
                    String.format(Locale.getDefault(), MainActivity.getStringSingle(R.string.format_NoSid), "Widget", sid),
                )
            } else if (field.responseId != "999999") {
                d.addField(field.sID)
                field.addListener(d)
                val interval = d.intervals!!.getInterval(field.sID)
                if (interval == -1) {
                    MainActivity.device?.addActivityField(field, 0) // JM added 0, see that method for rationale
                } else {
                    MainActivity.device?.addActivityField(field, interval)
                }
            }
        }
    }

    /** The value for the current car of a per-car list ("default,carCode:value,..."). */
    fun carValue(list: String): Int {
        val values = list.splitList()
        var carValue = values[0]
        for (i in 1 until values.size) {
            if (values[i].startsWith(MainActivity.car.toString() + ":")) carValue = values[i].splitList(":")[1]
        }
        return carValue.toInt()
    }

    /** `split(",")` without trailing empty items, as Java's `String.split`. */
    private fun String.splitList(separator: String = ","): List<String> = split(separator).dropLastWhile { it.isEmpty() }
}
