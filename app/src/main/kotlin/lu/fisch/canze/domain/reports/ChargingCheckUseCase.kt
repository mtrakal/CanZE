package lu.fisch.canze.domain.reports

import androidx.compose.runtime.Immutable
import lu.fisch.canze.domain.dtc.Dtc
import lu.fisch.canze.domain.dtc.DtcReadResult
import lu.fisch.canze.domain.dtc.DtcRepository

/** The active trouble codes of one ECU of the charging chain; [failure] when it could not be read. */
@Immutable
data class EcuFaults(val mnemonic: String, val dtcs: List<Dtc> = emptyList(), val failure: String? = null)

/** The charging chain after a failed charge: charger (BCB-OBC), vehicle controller (EVC), battery (LBC). */
@Immutable
data class ChargingCheckReport(val ecus: List<EcuFaults>) {
    val faults: Int get() = ecus.sumOf { it.dtcs.size }

    /** Every ECU answered and none has an active fault. */
    val clean: Boolean get() = ecus.all { it.failure == null && it.dtcs.isEmpty() }
}

/**
 * Reads the trouble codes of the charging chain in one go (zoeweb's "charging system quick check").
 * Only active codes count: tests not run yet are left out by the [DtcRepository].
 */
class ChargingCheckUseCase(private val dtc: DtcRepository) {
    suspend fun check(): ChargingCheckReport {
        if (!dtc.startDiagnostics()) return ChargingCheckReport(CHAIN.map { EcuFaults(it, failure = NO_CONNECTION) })
        return try {
            ChargingCheckReport(CHAIN.map { read(it) })
        } finally {
            dtc.endDiagnostics()
        }
    }

    private suspend fun read(mnemonic: String): EcuFaults = when (val result = dtc.read(mnemonic)) {
        is DtcReadResult.Read -> EcuFaults(mnemonic, result.dtcs)
        is DtcReadResult.Failed -> EcuFaults(mnemonic, failure = result.reason.toString())
    }

    companion object {
        val CHAIN: List<String> = listOf("BCB-OBC", "EVC", "LBC")
        const val NO_CONNECTION = "no connection"
    }
}
