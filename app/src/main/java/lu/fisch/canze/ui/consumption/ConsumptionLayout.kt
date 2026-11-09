package lu.fisch.canze.ui.consumption

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import lu.fisch.canze.R
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.WidgetPalette
import lu.fisch.canze.widgets.WidgetSpec
import lu.fisch.canze.widgets.toWidgetHex

/**
 * Which of the three layouts `ConsumptionActivity` inflated: `activity_consumption`,
 * `activity_consumption_mi` (miles mode) or `activity_consumption_dash` (a car dash display).
 */
enum class ConsumptionLayout {
    STANDARD,
    MILES,
    DASH,
    ;

    companion object {
        /** Below this the window is a car dash display (1280 × 400). */
        private const val DASH_LIMIT = 480

        /**
         * As `ConsumptionActivity.onCreate`: the dash layout when the window is less than 480
         * pixels wide or less than 480 high in scaled pixels ("sp", the font scale included).
         */
        fun of(widthPx: Int, heightPx: Int, scaledDensity: Float, milesMode: Boolean): ConsumptionLayout = when {
            heightPx / scaledDensity < DASH_LIMIT || widthPx < DASH_LIMIT -> DASH
            milesMode -> MILES
            else -> STANDARD
        }
    }
}

private const val POWER = "800.6109.24"
private const val SOC = "42e.0"
private const val POWER_DELTA = "800.6108.24"
private const val SPEED = "5d7.0"
private const val CONSUMPTION = "800.6104.24"
private const val USAGE = "800.6100.24"
internal const val RANGE_DELTA = "800.6107.24"
private const val RANGE = "654.42"

/** `custom:intervals` of the plots (ms). */
private const val INTERVAL_SLOW = 10_000
private const val INTERVAL_POWER_DELTA = 2_000

private const val POWER_RANGES = "{'sid':'$POWER','color':'#cc00ff','from':-100,'to':-1}," +
    "{'sid':'$POWER','color':'#3ee9ff','from':-1,'to':1}," +
    "{'sid':'$POWER','color':'#008a1d','from':1,'to':20}," +
    "{'sid':'$POWER','color':'#ffaa17','from':20,'to':33}," +
    "{'sid':'$POWER','color':'#FF0000','from':33,'to':100}"

private const val SPEED_RANGES = "{'sid':'$SPEED','color':'#008a1d','from':0,'to':70}," +
    "{'sid':'$SPEED','color':'#ffaa17','from':70,'to':100}," +
    "{'sid':'$SPEED','color':'#FF0000','from':100,'to':130}," +
    "{'sid':'$SPEED','color':'#cc00ff','from':130,'to':160}"

private const val USAGE_RANGES = "{'sid':'$USAGE','color':'#000000','from':-1000,'to':0}," +
    "{'sid':'$USAGE','color':'#AA0000','from':0,'to':11000}"

private fun fields(pollFields: Boolean, vararg sids: String) = if (pollFields) sids.joinToString(",") else null

/** The upper plot: power and state of charge (the dash layout: power and power delta). */
@Composable
internal fun powerPlotSpec(layout: ConsumptionLayout, pollFields: Boolean): WidgetSpec = when (layout) {
    ConsumptionLayout.DASH -> WidgetSpec(
        widget = "Timeplot", fieldSID = fields(pollFields, POWER, POWER_DELTA), text = stringResource(R.string.graph_PowerDelta),
        axisMinY = "-30", axisMaxY = "70", axisMinYAlt = "-30", axisMaxYAlt = "70", majorTicks = "15", minorTicks = "5",
        colorRanges = "[$POWER_RANGES,{'sid':'$POWER_DELTA','color':'#ffff00','from':-30,'to':0}," +
            "{'sid':'$POWER_DELTA','color':'#ff0000','from':0,'to':70}]",
        intervals = "{'$POWER_DELTA':$INTERVAL_POWER_DELTA}", options = "{'$POWER':'gradient','$POWER_DELTA':'alt'}",
        backgroundColor = CanzeTheme.colors.widgetBackground, foregroundColor = CanzeTheme.colors.widgetForeground,
    )

    else -> WidgetSpec(
        widget = "Timeplot", fieldSID = fields(pollFields, POWER, SOC),
        // the miles layout has the title as a literal and no colour for the state of charge
        text = if (layout == ConsumptionLayout.MILES) "Power (kWh), SOC (%)" else stringResource(R.string.graph_PowerSoc),
        axisMinY = "-30", axisMaxY = "70", axisMinYAlt = "0", axisMaxYAlt = "100", majorTicks = "15", minorTicks = "5",
        colorRanges = if (layout == ConsumptionLayout.MILES) {
            "[$POWER_RANGES]"
        } else {
            "[$POWER_RANGES,{'sid':'$SOC','color':'${CanzeTheme.colors.widgetForeground.toWidgetHex()}','from':0, 'to':100}]"
        },
        intervals = "{'$SOC':$INTERVAL_SLOW}", options = "{'$POWER':'gradient','$SOC':'alt,dot'}",
        backgroundColor = CanzeTheme.colors.widgetBackground, foregroundColor = CanzeTheme.colors.widgetForeground,
    )
}

/** The middle plot: speed and consumption. */
@Composable
internal fun speedPlotSpec(layout: ConsumptionLayout, pollFields: Boolean): WidgetSpec = WidgetSpec(
    widget = "Timeplot", fieldSID = fields(pollFields, SPEED, CONSUMPTION), text = stringResource(R.string.graph_SpeedConsumption),
    axisMinY = "0", axisMaxY = if (layout == ConsumptionLayout.MILES) "100" else "160",
    axisMinYAlt = "0", axisMaxYAlt = if (layout == ConsumptionLayout.MILES) "64" else "40",
    majorTicks = "20", minorTicks = "10",
    colorRanges = when (layout) {
        ConsumptionLayout.STANDARD -> "[$SPEED_RANGES,{'sid':'$CONSUMPTION','color':'${CanzeTheme.colors.widgetForeground.toWidgetHex()}','from':0,'to':40}]"
        else -> "[$USAGE_RANGES,$SPEED_RANGES]"
    },
    intervals = "{}", options = "{'$SPEED':'gradient','$CONSUMPTION':'alt'}",
    backgroundColor = CanzeTheme.colors.widgetBackground, foregroundColor = CanzeTheme.colors.widgetForeground,
)

/** The delta colour ranges of the range plot (without brackets): transparent green below 0, red above. */
internal fun deltaColorRanges(): String =
    "{'sid':'$RANGE_DELTA','color':'${WidgetPalette.deltaGreen.toWidgetHex()}','from':-12,'to':0}," +
        "{'sid':'$RANGE_DELTA','color':'${WidgetPalette.deltaRed.toWidgetHex()}','from':0,'to':12}"

/** The lower plot (not in the dash layout): range delta and range, the other way round in miles. */
@Composable
internal fun rangePlotSpec(layout: ConsumptionLayout, pollFields: Boolean): WidgetSpec = if (layout == ConsumptionLayout.MILES) {
    WidgetSpec(
        widget = "Timeplot", fieldSID = fields(pollFields, RANGE, RANGE_DELTA), text = stringResource(R.string.graph_RangeDelta),
        axisMinY = "0", axisMaxY = "120,64:200,128:200", axisMinYAlt = "-8", axisMaxYAlt = "8", majorTicks = "30", minorTicks = "10",
        colorRanges = "[{'sid':'$RANGE_DELTA','color':'#8000ff00','from':-12,'to':0},{'sid':'$RANGE_DELTA','color':'#80ff0000','from':0,'to':12}]",
        intervals = "{'$RANGE':$INTERVAL_SLOW,'$RANGE_DELTA':$INTERVAL_SLOW}", options = "{'$RANGE':'dot','$RANGE_DELTA':'alt,gradient'}",
        backgroundColor = CanzeTheme.colors.widgetBackground, foregroundColor = CanzeTheme.colors.widgetForeground,
    )
} else {
    WidgetSpec(
        widget = "Timeplot", fieldSID = fields(pollFields, RANGE_DELTA, RANGE), text = stringResource(R.string.graph_DeltaRange),
        axisMinY = "-12", axisMaxY = "12", axisMinYAlt = "0", axisMaxYAlt = "180,64:320,128:320", majorTicks = "6", minorTicks = "2",
        colorRanges = "[${deltaColorRanges()},{'sid':'$RANGE','color':'${CanzeTheme.colors.widgetForeground.toWidgetHex()}','from':0,'to':1000}]",
        intervals = "{'$RANGE_DELTA':$INTERVAL_SLOW,'$RANGE':$INTERVAL_SLOW}", options = "{'$RANGE_DELTA':'gradient','$RANGE':'alt,dot'}",
        backgroundColor = CanzeTheme.colors.widgetBackground, foregroundColor = CanzeTheme.colors.widgetForeground,
    )
}
