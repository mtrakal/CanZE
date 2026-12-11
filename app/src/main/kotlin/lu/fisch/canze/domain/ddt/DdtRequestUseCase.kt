package lu.fisch.canze.domain.ddt

import java.util.Locale
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse
import lu.fisch.canze.domain.obd.Uds

/** The answer to a [DdtRequest]: its bytes, or why there is none. */
sealed interface DdtAnswer {
    data class Done(val bytes: List<Int>) : DdtAnswer

    data class Failed(val reason: String) : DdtAnswer
}

/**
 * Sends the requests of DDT definitions and decodes their answers. This is the plain transport:
 * reads, and the writes the caller has already backed up and confirmed.
 */
class DdtRequestUseCase(private val obd: ObdRepository) {
    /** Starts the extended diagnostic session ([DdtEcu.address] `startDiag`). */
    suspend fun startSession(ecu: DdtEcu): DdtAnswer {
        val answer = obd.request(ecu.address, ecu.address.startDiag)
        return check(answer, ecu.address.startDiag, 0)
    }

    /** Sends [request] with [values] (by data name) set in its sent bytes. */
    suspend fun send(ecu: DdtEcu, request: DdtRequest, values: Map<String, DdtValue> = emptyMap()): DdtAnswer {
        val bytes = build(ecu, request, values) ?: return DdtAnswer.Failed("can't code the values of ${request.name}")
        return check(obd.request(ecu.address, Uds.requestKey(bytes)), request.reply, request.minBytes)
    }

    /** The bytes [request] sends with [values] (by data name), null if one does not fit. */
    fun build(ecu: DdtEcu, request: DdtRequest, values: Map<String, DdtValue>): List<Int>? =
        request.sentItems.fold(Uds.bytes(request.sent)) { bytes, item ->
            val value = values[item.data]
            when {
                bytes == null || value == null -> bytes
                else -> ecu.data[item.data]?.let { DdtCodec.putValue(bytes, item, it, value, ecu.littleEndian) }
            }
        }

    /** The values of the items of [request] in its [answer], by data name; items the answer is too short for are left out. */
    fun values(ecu: DdtEcu, request: DdtRequest, answer: List<Int>): Map<String, DdtValue> = request.received
        .mapNotNull { item -> ecu.data[item.data]?.let { data -> DdtCodec.value(answer, item, data, ecu.littleEndian)?.let { item.data to it } } }
        .toMap()

    private fun check(answer: ObdResponse, reply: String, minBytes: Int): DdtAnswer = when (answer) {
        is ObdResponse.Error -> DdtAnswer.Failed(answer.reason.ifEmpty { "no answer" })

        is ObdResponse.Data -> {
            val hex = answer.hex.lowercase(Locale.ROOT)
            val bytes = Uds.bytes(hex)
            when {
                hex.startsWith(Uds.NEGATIVE) -> DdtAnswer.Failed(Uds.negative(hex))
                bytes == null -> DdtAnswer.Failed("not hex: $hex")
                !hex.startsWith(reply.lowercase(Locale.ROOT)) -> DdtAnswer.Failed("unexpected answer $hex")
                bytes.size < minBytes -> DdtAnswer.Failed("$minBytes bytes expected: $hex")
                else -> DdtAnswer.Done(bytes)
            }
        }
    }
}
