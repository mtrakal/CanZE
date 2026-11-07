package lu.fisch.canze.data.fieldlogging

import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.classes.LoggingLogger
import lu.fisch.canze.domain.fieldlogging.FieldLoggingRepository
import lu.fisch.canze.domain.fieldlogging.LoggableField
import lu.fisch.canze.domain.fieldlogging.LoggedField

/** [FieldLoggingRepository] over the [LoggingLogger] singleton (loaded from the settings on first use). */
class LoggingLoggerRepository(
    private val logger: () -> LoggingLogger = { LoggingLogger.instance },
    private val findField: (String) -> Field? = { Fields.instance.getBySID(it) },
) : FieldLoggingRepository {

    override fun field(sid: String): LoggableField? = findField(sid)?.toLoggable()

    override fun loggedFields(): List<LoggedField> = logger().loggingFields.map { LoggedField(it.field.toLoggable(), it.interval) }

    override fun add(sid: String, intervalSeconds: Int) {
        val field = findField(sid) ?: return
        logger().add(field, intervalSeconds)
    }

    override fun remove(sid: String) {
        val current = logger()
        current.remove(current.loggingFields.firstOrNull { it.field.sID == sid }?.field)
    }

    private fun Field.toLoggable() = LoggableField(sID, toString())
}
