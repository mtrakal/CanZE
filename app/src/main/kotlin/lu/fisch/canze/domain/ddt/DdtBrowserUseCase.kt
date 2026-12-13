package lu.fisch.canze.domain.ddt

import androidx.compose.runtime.Immutable
import java.util.Locale
import lu.fisch.canze.domain.obd.Uds

/** Where ECU definitions come from: a file the user picked, one ECU (JSON) or a DDT4All archive (`ecu.zip`). */
interface DdtDefinitions {
    /** The ECU at [location] or the ECUs of the archive at [location], or why it can't be read. */
    suspend fun open(location: String): Result<DdtFile>

    /** The ECU in the [entry] of the archive at [location]. */
    suspend fun openEntry(location: String, entry: String): Result<DdtEcu>
}

/** A picked file: one ECU, or an archive with the ECUs of [Archive.entries]. */
@Immutable
sealed interface DdtFile {
    data class Ecu(val ecu: DdtEcu) : DdtFile

    data class Archive(val entries: List<DdtArchiveEntry>) : DdtFile
}

/**
 * An ECU file of an archive: [file] is its entry, the rest comes from the archive's index (DDT4All
 * `db.json`): [group] the kind of ECU, [projects] the cars (Renault codes, ZOE is `x10` and `x10Ph2`),
 * [address] its diagnostic address (hex), [idents] the identifications of the ECUs it fits.
 */
@Immutable
data class DdtArchiveEntry(
    val file: String,
    val name: String = file.removeSuffix(".json"),
    val group: String = "",
    val projects: List<String> = emptyList(),
    val address: String = "",
    val idents: List<EcuIdent> = emptyList(),
) {
    /** True if the index says the ECU is in a ZOE. */
    val zoe: Boolean
        get() = projects.any { it.lowercase(Locale.ROOT).startsWith("x10") }

    /** True if every word of [query] is in the file, name, group or a project (any case). */
    fun matches(query: String): Boolean {
        val text = (listOf(file, name, group) + projects).joinToString(" ").lowercase(Locale.ROOT)
        return query.lowercase(Locale.ROOT).split(' ').filter { it.isNotBlank() }.all { it in text }
    }
}

/** The answer of a read request: its decoded values, or why there are none. */
@Immutable
sealed interface DdtReading {
    data class Values(val values: Map<String, DdtValue>) : DdtReading

    data class Failed(val reason: String) : DdtReading
}

/**
 * Runs the read requests of an ECU definition the user opened. Only requests that read (by their
 * service, see [isRead]) are sent: what the definition says about the others is not trusted.
 */
class DdtBrowserUseCase(private val ddt: DdtRequestUseCase) {
    /** Opens a diagnostics session, sends [request] and decodes its answer. */
    suspend fun read(ecu: DdtEcu, request: DdtRequest): DdtReading {
        require(request.isRead) { "${request.name} is no read request" }
        val answer = (ddt.startSession(ecu) as? DdtAnswer.Failed)?.let { DdtAnswer.Failed("session: ${it.reason}") }
            ?: ddt.send(ecu, request)
        return when (answer) {
            is DdtAnswer.Failed -> DdtReading.Failed(answer.reason)
            is DdtAnswer.Done -> DdtReading.Values(ddt.values(ecu, request, answer.bytes))
        }
    }
}

/** True for requests that only read: not marked manual and with a read service (KWP2000 / UDS). */
val DdtRequest.isRead: Boolean
    get() = !manual && Uds.bytes(sent)?.firstOrNull() in READ_SERVICES

private val READ_SERVICES = setOf(
    0x17, // read status of DTCs (KWP)
    0x18, // read DTCs by status (KWP)
    0x19, // read DTC information
    0x1a, // read ECU identification (KWP)
    0x21, // read data by local identifier (KWP)
    0x22, // read data by identifier
)
