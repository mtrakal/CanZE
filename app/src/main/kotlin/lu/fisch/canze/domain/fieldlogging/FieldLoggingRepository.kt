package lu.fisch.canze.domain.fieldlogging

import androidx.compose.runtime.Immutable

/** A field that can be logged; [label] as the lists show it ("sid : name [unit]"). */
data class LoggableField(val sid: String, val label: String)

/** A field the data logger records every [intervalSeconds] seconds. */
@Immutable
data class LoggedField(val field: LoggableField, val intervalSeconds: Int)

/** The fields the data logger records (stored in the settings, polled by the device). */
interface FieldLoggingRepository {
    /** The field with this SID, null if the car does not have it. */
    fun field(sid: String): LoggableField?

    fun loggedFields(): List<LoggedField>

    /** Logs the field every [intervalSeconds] seconds; a field already logged stays as it is. */
    fun add(sid: String, intervalSeconds: Int)

    fun remove(sid: String)
}
