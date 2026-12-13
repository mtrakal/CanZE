package lu.fisch.canze.domain.expert

import java.util.Locale
import lu.fisch.canze.domain.ddt.EcuIdent
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse
import lu.fisch.canze.domain.obd.Uds

/** The outcome of a step of the expert mode: the record (bytes) read or written, or why not. */
sealed interface ExpertResult {
    /** [backup]: what a write kept before it changed the record, null for reads and restores. */
    data class Done(val record: List<Int>, val backup: ExpertBackup? = null) : ExpertResult

    data class Failed(val reason: String) : ExpertResult
}

/**
 * Reads and writes the records of the [ExpertFunction]s with UDS: a diagnostic session first, `22`
 * to read, `2e` to write. A write never goes out without the record read just before it stored in
 * [backups], and it is read back afterwards: [ExpertResult.Done] holds what the ECU reports then.
 */
class ExpertConfigUseCase(private val obd: ObdRepository, private val backups: ExpertBackups, private val now: () -> Long = System::currentTimeMillis) {
    suspend fun read(function: ExpertFunction): ExpertResult {
        val session = startSession(function.ecu)
        val read = readRecord(function.ecu, function.did, function.length)
        // a read that fails after a failed session most likely failed for the session
        return if (read is ExpertResult.Failed && session != null) ExpertResult.Failed("$session; ${read.reason}") else read
    }

    /** The version of [ecu] (KWP2000 `21 80`), null if it does not tell. */
    suspend fun identify(ecu: EcuAddress): EcuIdent? = (obd.request(ecu, IDENTIFICATION) as? ObdResponse.Data)?.let { EcuIdent.parse(it.hex) }

    /** Reads the record [did] of the ECU of [function], laid out as its own record (for [ExpertPreset.fromDid]). */
    suspend fun readOther(function: ExpertFunction, did: String): ExpertResult = read(function.copy(did = did))

    /** Writes [values] (by [ExpertField.key], writable fields only) over the current record. */
    suspend fun write(function: ExpertFunction, values: Map<String, Int>): ExpertResult {
        val session = startSession(function.ecu)
        val read = if (session == null) readRecord(function.ecu, function.did, function.length) else ExpertResult.Failed(session)
        return if (read is ExpertResult.Done) writeOver(function, read.record, values) else read
    }

    /** Writes the record of [backup] back as it was before. */
    suspend fun restore(backup: ExpertBackup): ExpertResult {
        val record = bytes(backup.before)
        val session = record?.let { startSession(backup.ecu) }
        val result = when {
            record == null -> ExpertResult.Failed("backup is not hex: ${backup.before}")
            session != null -> ExpertResult.Failed(session)
            else -> writeAndVerify(backup.ecu, backup.did, record)
        }
        if (result is ExpertResult.Done && result.record == record) backups.markRestored(backup.id)
        return result
    }

    /** Keeps [before] as a backup and writes it with [values]; nothing when they are in it already. */
    private suspend fun writeOver(function: ExpertFunction, before: List<Int>, values: Map<String, Int>): ExpertResult {
        val after = function.fields
            .filter { it.writable && it.key in values }
            .fold(before) { record, field -> field.bits.write(record, values.getValue(field.key)) }
        if (after == before) return ExpertResult.Done(before)
        val backup = ExpertBackup(
            id = now().toString(Character.MAX_RADIX) + function.key,
            timeMs = now(),
            function = function.key,
            ecu = function.ecu,
            did = function.did,
            before = hex(before),
            after = hex(after),
        )
        backups.add(backup)
        return when (val written = writeAndVerify(function.ecu, function.did, after)) {
            is ExpertResult.Done -> written.copy(backup = backup)
            is ExpertResult.Failed -> written
        }
    }

    private suspend fun writeAndVerify(ecu: EcuAddress, did: String, record: List<Int>): ExpertResult {
        val answer = obd.request(ecu, WRITE_ANSWER + did + hex(record))
        failure(answer, WRITE_ANSWER + did)?.let { return ExpertResult.Failed("write: $it") }
        return when (val back = readRecord(ecu, did, record.size)) {
            is ExpertResult.Failed -> ExpertResult.Failed("written, but the read-back failed: ${back.reason}")
            is ExpertResult.Done -> if (back.record == record) back else ExpertResult.Failed("the ECU kept ${hex(back.record)} instead of ${hex(record)}")
        }
    }

    /** Null when the session started, else why not. */
    private suspend fun startSession(ecu: EcuAddress): String? = failure(obd.request(ecu, ecu.startDiag), ecu.startDiag)?.let { "session: $it" }

    private suspend fun readRecord(ecu: EcuAddress, did: String, length: Int): ExpertResult {
        val echo = READ_ANSWER + did
        val answer = obd.request(ecu, echo)
        failure(answer, echo)?.let { return ExpertResult.Failed("read: $it") }
        val record = bytes((answer as ObdResponse.Data).hex.lowercase(Locale.ROOT).removePrefix(echo))
        return when {
            record == null -> ExpertResult.Failed("read: not hex: ${answer.hex}")
            record.size < length -> ExpertResult.Failed("read: $length bytes expected: ${answer.hex}")
            else -> ExpertResult.Done(record.take(length))
        }
    }

    /** Null for a positive answer starting with [expected], else what went wrong. */
    private fun failure(answer: ObdResponse, expected: String): String? = when (answer) {
        is ObdResponse.Error -> answer.reason.ifEmpty { "no answer" }

        is ObdResponse.Data -> {
            val hex = answer.hex.lowercase(Locale.ROOT)
            when {
                hex.startsWith(Uds.NEGATIVE) -> negative(hex)
                !hex.startsWith(expected.lowercase(Locale.ROOT)) -> "unexpected answer $hex"
                else -> null
            }
        }
    }

    companion object {
        private const val READ_ANSWER = "62"
        private const val WRITE_ANSWER = "6e"
        private const val IDENTIFICATION = "6180"
        fun negative(hex: String): String = Uds.negative(hex)

        fun hex(record: List<Int>): String = Uds.hex(record)

        /** The bytes of [hex], null if it is not hex (or of odd length). */
        fun bytes(hex: String): List<Int>? = Uds.bytes(hex)
    }
}
