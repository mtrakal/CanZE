package lu.fisch.canze.domain.ddt

import androidx.compose.runtime.Immutable
import java.util.Locale
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse

/**
 * The identification of an ECU as DDT4All matches it (`autoidents` of its index): from the KWP2000
 * answer `61 80`, byte 7 is the diagnostic version (decimal), bytes 8-10 the supplier (ASCII),
 * bytes 16-17 the software version and 18-19 the version (hex).
 */
@Immutable
data class EcuIdent(val diagVersion: String, val supplier: String, val soft: String, val version: String) {
    /** The same identification, as DDT4All compares them (blanks and case ignored). */
    fun sameAs(other: EcuIdent): Boolean = normal() == other.normal()

    /** How close [other] is: 2 for the diagnostic version and for the supplier, 1 for each version; [EXACT] if all match. */
    fun closeness(other: EcuIdent): Int {
        val a = normal()
        val b = other.normal()
        return listOf(
            (a.diagVersion == b.diagVersion) to 2,
            (a.supplier == b.supplier) to 2,
            (a.soft == b.soft) to 1,
            (a.version == b.version) to 1,
        ).sumOf { (same, points) -> if (same) points else 0 }
    }

    private fun normal() = EcuIdent(
        diagVersion.trim().trimStart('0').ifEmpty { "0" },
        supplier.trim().uppercase(Locale.ROOT),
        soft.trim().uppercase(Locale.ROOT),
        version.trim().uppercase(Locale.ROOT),
    )

    companion object {
        const val EXACT = 6

        private const val DIAG_VERSION = 7
        private const val SUPPLIER = 8
        private const val SUPPLIER_LENGTH = 3
        private const val POSITIVE_ANSWER = 0x61
        private const val IDENTIFICATION_ID = 0x80
        private const val SOFT = 16
        private const val VERSION = 18
        private const val LENGTH = 20
        private const val HEX = 16

        /** The identification in a `61 80` answer ([hex]), null if it is no such answer. */
        fun parse(hex: String): EcuIdent? {
            val bytes = hex.chunked(2).mapNotNull { it.toIntOrNull(HEX) }
            if (bytes.size < LENGTH || bytes[0] != POSITIVE_ANSWER || bytes[1] != IDENTIFICATION_ID) return null
            fun hexOf(at: Int) = "%02X%02X".format(bytes[at], bytes[at + 1])
            return EcuIdent(
                diagVersion = bytes[DIAG_VERSION].toString(),
                supplier = bytes.subList(SUPPLIER, SUPPLIER + SUPPLIER_LENGTH).map { it.toChar() }.joinToString(""),
                soft = hexOf(SOFT),
                version = hexOf(VERSION),
            )
        }
    }
}

/** How an archive entry fits the car: its identification is the car's, or the closest one of a ZOE for that ECU. */
enum class CarMatch { EXACT, CLOSE }

/**
 * The entries of [entries] that fit the ECUs of the car ([car], identifications by DDT address):
 * per address the entries with the car's identification, or else the ZOE entries closest to it
 * (at least the diagnostic version or the supplier the same).
 */
fun carMatches(entries: List<DdtArchiveEntry>, car: Map<String, EcuIdent>): Map<String, CarMatch> {
    val matches = mutableMapOf<String, CarMatch>()
    val byAddress = entries.groupBy { it.address.uppercase(Locale.ROOT) }
    car.forEach { (address, ident) ->
        val candidates = byAddress[address.uppercase(Locale.ROOT)].orEmpty()
        val exact = candidates.filter { entry -> entry.idents.any { it.sameAs(ident) } }
        if (exact.isNotEmpty()) {
            exact.forEach { matches[it.file] = CarMatch.EXACT }
            return@forEach
        }
        val scored = candidates.filter { it.zoe }.associateWith { entry -> entry.idents.maxOfOrNull { it.closeness(ident) } ?: 0 }
        val best = scored.values.maxOrNull() ?: 0
        if (best >= MIN_CLOSENESS) scored.filterValues { it == best }.keys.forEach { matches[it.file] = CarMatch.CLOSE }
    }
    return matches
}

private const val MIN_CLOSENESS = 2

/**
 * Reads the identification of every ECU a ZOE phase 1 can have (KWP2000 `21 80`), by its DDT4All
 * address. ECUs that do not answer (not fitted, asleep) are left out. A phase 2 answers none of them.
 */
class DdtCarScanUseCase(private val obd: ObdRepository) {
    suspend fun scan(): Map<String, EcuIdent> = PH1_ECUS.mapNotNull { (address, ids) ->
        val ecu = EcuAddress("DDT $address", toId = ids.first, fromId = ids.second)
        (obd.request(ecu, IDENTIFICATION) as? ObdResponse.Data)?.let { EcuIdent.parse(it.hex) }?.let { address to it }
    }.toMap()

    companion object {
        const val IDENTIFICATION = "6180"

        /** DDT4All address → CAN ids (request, answer) of a ZOE phase 1, as DDT4All maps them. */
        val PH1_ECUS: Map<String, Pair<Int, Int>> = mapOf(
            "01" to (0x740 to 0x760),
            "04" to (0x742 to 0x762),
            "0E" to (0x74e to 0x76e),
            "13" to (0x712 to 0x732),
            "26" to (0x745 to 0x765),
            "27" to (0x74d to 0x76d),
            "29" to (0x744 to 0x764),
            "2C" to (0x752 to 0x772),
            "2E" to (0x79c to 0x7bc),
            "3A" to (0x7d6 to 0x7d2),
            "51" to (0x743 to 0x763),
            "58" to (0x747 to 0x767),
            "67" to (0x792 to 0x793),
            "68" to (0x75a to 0x77e),
            "77" to (0x7ca to 0x7da),
            "86" to (0x782 to 0x7a2),
            "93" to (0x79b to 0x7bb),
            "95" to (0x7e4 to 0x7ec),
            "A8" to (0x796 to 0x7b6),
            "C0" to (0x799 to 0x7b9),
        )
    }
}
