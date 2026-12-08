package lu.fisch.canze.classes

import kotlinx.serialization.json.Json

/**
 * Reads the widget specs of the screens: color ranges, intervals, options. They are written with '
 * quotes, which the callers replace with " before parsing.
 */
internal val WidgetJson = Json {
    isLenient = true
    ignoreUnknownKeys = true
}
