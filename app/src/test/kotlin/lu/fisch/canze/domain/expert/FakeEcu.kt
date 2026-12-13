package lu.fisch.canze.domain.expert

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse

/**
 * Test double of one ECU with UDS records: `10c0` starts the session, `22` reads a record of [records],
 * `2e` writes it (positive answer `6e` + DID). [refuse] answers a request (by its positive answer
 * prefix, e.g. "6e6c6f") with that negative response instead; [keep] ignores writes (the ECU keeps the
 * old record). [ident] answers the identification (`6180`...), no answer when null. [requests] holds the
 * positive answers asked for, in order.
 */
class FakeEcu(val ecu: EcuAddress, records: Map<String, String>) : ObdRepository {
    val records = records.toMutableMap()
    val requests = mutableListOf<String>()
    val refuse = mutableMapOf<String, String>()
    var keep = false
    var session = true
    var ident: String? = null

    override fun observe(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, Double>> = emptyFlow()

    override fun observeText(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, String>> = emptyFlow()

    override suspend fun request(frame: FrameId, pausePoller: Boolean, updateFields: Boolean): ObdResponse = ObdResponse.Error("unexpected")

    override suspend fun request(ecu: EcuAddress, responseId: String): ObdResponse {
        requests += responseId
        val refused = refuse.entries.firstOrNull { responseId.startsWith(it.key) }?.value
        return when {
            ecu != this.ecu -> ObdResponse.Error("no answer")

            refused != null -> ObdResponse.Data(refused)

            responseId == ecu.startDiag -> if (session) ObdResponse.Data(ecu.startDiag) else ObdResponse.Error("no answer")

            responseId == "6180" -> ident?.let { ObdResponse.Data(it) } ?: ObdResponse.Error("no answer")

            responseId.startsWith("62") -> records[responseId.drop(2)]?.let { ObdResponse.Data(responseId + it) } ?: ObdResponse.Data("7f2231")

            responseId.startsWith("6e") -> {
                val did = responseId.substring(2, 6)
                if (!keep) records[did] = responseId.drop(6)
                ObdResponse.Data("6e$did")
            }

            else -> ObdResponse.Error("unexpected")
        }
    }
}

/** Test double: the backups in memory, newest first. */
class MemoryExpertBackups : ExpertBackups {
    val entries = mutableListOf<ExpertBackup>()

    override fun list(): List<ExpertBackup> = entries.toList()

    override fun add(backup: ExpertBackup) {
        entries.add(0, backup)
    }

    override fun markRestored(id: String) {
        entries.replaceAll { if (it.id == id) it.copy(restored = true) else it }
    }
}
