package lu.fisch.canze.domain.expert

import java.util.Locale
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse

/** The outcome of a step of the expert mode: the record (bytes) read or written, or why not. */
sealed interface ExpertResult {
    data class Done(val record: List<Int>) : ExpertResult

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
        backups.add(
            ExpertBackup(
                id = now().toString(Character.MAX_RADIX) + function.key,
                timeMs = now(),
                function = function.key,
                ecu = function.ecu,
                did = function.did,
                before = hex(before),
                after = hex(after),
            ),
        )
        return writeAndVerify(function.ecu, function.did, after)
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
                hex.startsWith(NEGATIVE) -> negative(hex)
                !hex.startsWith(expected.lowercase(Locale.ROOT)) -> "unexpected answer $hex"
                else -> null
            }
        }
    }

    companion object {
        private const val READ_ANSWER = "62"
        private const val WRITE_ANSWER = "6e"
        private const val NEGATIVE = "7f"
        private const val HEX = 16
        private const val NRC_START = 4
        private const val NRC_END = 6

        /** UDS negative response codes (ISO 14229-1) the expert mode may meet. */
        private val NRC = mapOf(
            "10" to "general reject",
            "11" to "service not supported",
            "12" to "sub-function not supported",
            "13" to "wrong message length",
            "22" to "conditions not correct",
            "31" to "request out of range",
            "33" to "security access denied",
            "72" to "general programming failure",
            "7e" to "not supported in this session",
            "7f" to "service not supported in this session",
        )

        fun negative(hex: String): String {
            val code = hex.substring(NRC_START.coerceAtMost(hex.length), NRC_END.coerceAtMost(hex.length))
            return "refused ($hex${NRC[code]?.let { ": $it" }.orEmpty()})"
        }

        fun hex(record: List<Int>): String = record.joinToString("") { "%02x".format(Locale.ROOT, it) }

        /** The bytes of [hex], null if it is not hex (or of odd length). */
        fun bytes(hex: String): List<Int>? =
            if (hex.length % 2 != 0) null else hex.chunked(2).map { it.toIntOrNull(HEX) ?: return null }
    }
}
