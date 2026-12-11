package lu.fisch.canze.domain.expert

import androidx.compose.runtime.Immutable
import lu.fisch.canze.domain.obd.EcuAddress

/**
 * A record as it was before the expert mode wrote [after] over it: enough to write [before] back,
 * also after the function was changed or removed.
 */
@Immutable
data class ExpertBackup(
    val id: String,
    val timeMs: Long,
    /** [ExpertFunction.key]. */
    val function: String,
    val ecu: EcuAddress,
    val did: String,
    /** The record before the write, hex. */
    val before: String,
    /** The record written, hex. */
    val after: String,
    val restored: Boolean = false,
)

/** The backups of every write of the expert mode, newest first; kept on the phone. */
interface ExpertBackups {
    fun list(): List<ExpertBackup>

    fun add(backup: ExpertBackup)

    fun markRestored(id: String)
}
