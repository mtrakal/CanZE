package lu.fisch.canze.domain.ddt

import androidx.compose.runtime.Immutable
import lu.fisch.canze.domain.expert.ExpertBackup
import lu.fisch.canze.domain.expert.ExpertBackups
import lu.fisch.canze.domain.obd.Uds

/** The values of [request]'s data as they were before a write, kept in [record] (also on the phone). */
@Immutable
data class DdtBackup(val request: String, val values: Map<String, DdtValue>, val record: ExpertBackup)

/** A write: done (with the backup and the values read back after it), or why not. */
@Immutable
sealed interface DdtWriteResult {
    data class Done(val backup: DdtBackup, val after: Map<String, DdtValue>) : DdtWriteResult

    data class Failed(val reason: String) : DdtWriteResult
}

/**
 * Writes with a request of a definition the user opened, the way the expert functions do: the
 * values are read first (with the read request that has all the data of the write, [backupRequest])
 * and kept as a backup, then the write is sent and the values are read back. Only writes of data
 * (`2E` / `3B`) are sent, and only when such a read request exists.
 */
class DdtWriteUseCase(private val ddt: DdtRequestUseCase, private val backups: ExpertBackups, private val now: () -> Long = System::currentTimeMillis) {

    /** The read request whose answer has every data item [write] sends; null if there is none. */
    fun backupRequest(ecu: DdtEcu, write: DdtRequest): DdtRequest? {
        val names = write.sentItems.map { it.data }.toSet()
        return ecu.requests.firstOrNull { request -> request.isRead && request.received.map { it.data }.containsAll(names) }
            .takeIf { write.isWrite && names.isNotEmpty() }
    }

    /** Writes [values] (by data name; the data not in it keep their current value) with [request]. */
    suspend fun write(ecu: DdtEcu, request: DdtRequest, values: Map<String, DdtValue>): DdtWriteResult {
        val reader = backupRequest(ecu, request) ?: return DdtWriteResult.Failed("no read request with the data of ${request.name}")
        return read(ecu, request, reader, session = true).fold(
            onSuccess = { before -> writeOver(ecu, request, reader, before, before.values + values) },
            onFailure = { DdtWriteResult.Failed("backup: ${it.message}") },
        )
    }

    /** Writes the values of [backup] back; null when done. */
    suspend fun restore(ecu: DdtEcu, request: DdtRequest, backup: DdtBackup): String? {
        val failure = (ddt.startSession(ecu) as? DdtAnswer.Failed)?.let { "session: ${it.reason}" }
            ?: (ddt.send(ecu, request, backup.values) as? DdtAnswer.Failed)?.reason
        if (failure == null) backups.markRestored(backup.record.id)
        return failure
    }

    private suspend fun writeOver(ecu: DdtEcu, request: DdtRequest, reader: DdtRequest, before: Read, values: Map<String, DdtValue>): DdtWriteResult {
        val sent = ddt.build(ecu, request, values) ?: return DdtWriteResult.Failed("can't code the values of ${request.name}")
        val record = ExpertBackup(
            id = now().toString(Character.MAX_RADIX) + request.name.hashCode().toString(Character.MAX_RADIX),
            timeMs = now(),
            function = "${ecu.name}: ${request.name}",
            ecu = ecu.address,
            did = reader.sent,
            before = Uds.hex(before.answer),
            after = Uds.hex(sent),
        )
        backups.add(record)
        val backup = DdtBackup(request.name, before.values, record)
        return when (val answer = ddt.send(ecu, request, values)) {
            is DdtAnswer.Failed -> DdtWriteResult.Failed(answer.reason)
            is DdtAnswer.Done -> DdtWriteResult.Done(backup, read(ecu, request, reader, session = false).getOrNull()?.values.orEmpty())
        }
    }

    /** The values of [write]'s data read with [reader]; fails when one is missing. */
    private suspend fun read(ecu: DdtEcu, write: DdtRequest, reader: DdtRequest, session: Boolean): Result<Read> {
        val opened = if (session) ddt.startSession(ecu) else DdtAnswer.Done(emptyList())
        val answer = (opened as? DdtAnswer.Failed) ?: ddt.send(ecu, reader)
        return when (answer) {
            is DdtAnswer.Failed -> Result.failure(IllegalStateException(answer.reason))

            is DdtAnswer.Done -> {
                val names = write.sentItems.map { it.data }
                val values = ddt.values(ecu, reader, answer.bytes).filterKeys { it in names }
                if (values.keys.containsAll(names)) Result.success(Read(answer.bytes, values)) else Result.failure(IllegalStateException("answer too short"))
            }
        }
    }

    private class Read(val answer: List<Int>, val values: Map<String, DdtValue>)
}

/** True for requests that write data: write by identifier (`2E`) or by local identifier (`3B`). */
val DdtRequest.isWrite: Boolean
    get() = Uds.bytes(sent)?.firstOrNull() in WRITE_SERVICES

private val WRITE_SERVICES = setOf(0x2e, 0x3b)
