package lu.fisch.canze.domain.ddt

import androidx.compose.runtime.Immutable
import lu.fisch.canze.domain.obd.Uds

/** Where ECU definitions come from: [open] reads the one at [location] (a file the user picked). */
fun interface DdtDefinitions {
    /** The ECU defined at [location], or why it can't be read (no file, no DDT4All ECU). */
    suspend fun open(location: String): Result<DdtEcu>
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
