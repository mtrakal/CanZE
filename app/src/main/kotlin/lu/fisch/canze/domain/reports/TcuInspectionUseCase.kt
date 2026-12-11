package lu.fisch.canze.domain.reports

import androidx.compose.runtime.Immutable
import lu.fisch.canze.domain.ddt.DdtAnswer
import lu.fisch.canze.domain.ddt.DdtData
import lu.fisch.canze.domain.ddt.DdtEcu
import lu.fisch.canze.domain.ddt.DdtItem
import lu.fisch.canze.domain.ddt.DdtRequest
import lu.fisch.canze.domain.ddt.DdtRequestUseCase
import lu.fisch.canze.domain.ddt.DdtValue
import lu.fisch.canze.domain.obd.EcuAddress

/** What the TCU answered: a value per [TcuInspectionUseCase.KEYS] key it had; [reachable] false if it said nothing. */
@Immutable
data class TcuReport(val reachable: Boolean, val values: Map<String, DdtValue> = emptyMap(), val failure: String? = null)

/**
 * Reads the identity, SIM and backend settings of the telematics unit (ZOE phase 1, `TCU_GEN2_V3.2`)
 * with the DDT engine, and restarts it (ECU reset, not persistent: the fix for a TCU that stopped
 * talking to the network). The TCU sleeps often: the session is tried a few times.
 */
class TcuInspectionUseCase(private val ddt: DdtRequestUseCase) {
    suspend fun inspect(): TcuReport {
        val session = wake()
        val values = mutableMapOf<String, DdtValue>()
        for (request in READS) {
            val answer = ddt.send(ECU, request) as? DdtAnswer.Done ?: continue
            ddt.values(ECU, request, answer.bytes).forEach { (data, value) -> KEY_OF[data]?.let { values[it] = value } }
        }
        return TcuReport(reachable = session == null || values.isNotEmpty(), values = values, failure = session?.takeIf { values.isEmpty() })
    }

    /** Restarts the TCU; null when it acknowledged, else why not. */
    suspend fun reboot(): String? {
        wake()
        return (ddt.send(ECU, RESET) as? DdtAnswer.Failed)?.reason
    }

    /** Null once the session started, else the last reason. */
    private suspend fun wake(): String? {
        var reason: String? = null
        repeat(WAKE_TRIES) {
            when (val answer = ddt.startSession(ECU)) {
                is DdtAnswer.Done -> return null
                is DdtAnswer.Failed -> reason = answer.reason
            }
        }
        return reason
    }

    companion object {
        private const val WAKE_TRIES = 3

        /** The keys in the order of the report. */
        val KEYS: List<String> = listOf(
            "vin", "software", "software_version", "hardware", "imei", "phone", "network", "registered",
            "apn", "sms_center", "backend_url", "ip", "wifi",
        )

        private fun text(name: String, bytes: Int) = DdtData(name, bytes = bytes, ascii = true)

        private fun read(did: String, vararg items: Pair<DdtItem, String>) = DdtRequest(
            name = "DataRead.$did",
            sent = "22$did",
            reply = "62$did",
            received = items.map { it.first },
        ) to items.associate { it.first.data to it.second }

        // positions and lengths from TCU_GEN2_V3.2 (DDT4All)
        private val REQUESTS = listOf(
            read("f190", DdtItem("VIN", 4) to "vin"),
            read("f194", DdtItem("Software", 4) to "software", DdtItem("SoftwareVersion", 17) to "software_version"),
            read("f192", DdtItem("Hardware", 4) to "hardware"),
            read("fd1c", DdtItem("IMEI", 4) to "imei"),
            read("6c95", DdtItem("ISDN", 4) to "phone"),
            read("fd70", DdtItem("Network", 4) to "network"),
            read("fd71", DdtItem("Registered", 4) to "registered"),
            read("fd30", DdtItem("APN", 4) to "apn"),
            read("6c24", DdtItem("SmsCenter", 4) to "sms_center"),
            read("6c10", DdtItem("ObsUrl", 4) to "backend_url"),
            read("6d49", DdtItem("Ip", 5) to "ip"),
            read("6d01", DdtItem("Wifi", 4) to "wifi"),
        )
        private val READS = REQUESTS.map { it.first }
        private val KEY_OF = REQUESTS.flatMap { it.second.entries }.associate { it.key to it.value }

        val RESET = DdtRequest("ECUReset.hardReset", "1101", "5101", manual = true)

        val ECU = DdtEcu(
            name = "TCU",
            address = EcuAddress("TCU", toId = 0x7ca, fromId = 0x7da),
            requests = READS + RESET,
            data = listOf(
                text("VIN", 17), text("Software", 13), text("SoftwareVersion", 3), text("Hardware", 13), text("IMEI", 15),
                text("ISDN", 32), text("Network", 25), DdtData("Registered"), text("APN", 32), text("SmsCenter", 32),
                text("ObsUrl", 128), DdtData("Ip", bits = 32, bytes = 4), text("Wifi", 128),
            ).associateBy { it.name },
        )
    }
}
