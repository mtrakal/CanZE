package lu.fisch.canze.domain.reports

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.dtc.DiagnosticEcu
import lu.fisch.canze.domain.dtc.Dtc
import lu.fisch.canze.domain.dtc.DtcClearResult
import lu.fisch.canze.domain.dtc.DtcFailure
import lu.fisch.canze.domain.dtc.DtcProgress
import lu.fisch.canze.domain.dtc.DtcReadResult
import lu.fisch.canze.domain.dtc.DtcRepository

/** Answers [read] from [results]; counts the diagnostics sessions. */
class FakeDtcRepository(private val connected: Boolean = true, private val results: Map<String, DtcReadResult> = emptyMap()) : DtcRepository {
    val reads = mutableListOf<String>()
    var started = 0
    var ended = 0

    override fun ecus(): List<DiagnosticEcu> = emptyList()

    override suspend fun startDiagnostics(): Boolean {
        started++
        return connected
    }

    override suspend fun read(ecuMnemonic: String, progress: (DtcProgress) -> Unit): DtcReadResult {
        reads += ecuMnemonic
        return results[ecuMnemonic] ?: DtcReadResult.Read(emptyList(), emptyList())
    }

    override suspend fun clear(ecuMnemonic: String, progress: (DtcProgress) -> Unit): DtcClearResult = DtcClearResult.Cleared(emptyList())

    override suspend fun endDiagnostics() {
        ended++
    }
}

/** The charging chain is read in one diagnostics session; failures and faults are reported per ECU. */
class ChargingCheckUseCaseTest :
    ShouldSpec({
        val fault = Dtc("0a5c84", "P0A5C84", "Charger fault", 0x09, "active")

        should("read the three ECUs in one session") {
            val dtc = FakeDtcRepository(
                results = mapOf(
                    "BCB-OBC" to DtcReadResult.Read(listOf(fault), emptyList()),
                    "LBC" to DtcReadResult.Failed(DtcFailure.InitFailed, emptyList()),
                ),
            )

            val report = ChargingCheckUseCase(dtc).check()

            dtc.reads shouldBe listOf("BCB-OBC", "EVC", "LBC")
            dtc.started shouldBe 1
            dtc.ended shouldBe 1
            report.ecus shouldBe listOf(
                EcuFaults("BCB-OBC", listOf(fault)),
                EcuFaults("EVC"),
                EcuFaults("LBC", failure = "InitFailed"),
            )
            report.faults shouldBe 1
            report.clean shouldBe false
        }

        should("report a clean chain") {
            ChargingCheckUseCase(FakeDtcRepository()).check().clean shouldBe true
        }

        should("read nothing without a dongle") {
            val dtc = FakeDtcRepository(connected = false)

            val report = ChargingCheckUseCase(dtc).check()

            dtc.reads shouldBe emptyList()
            dtc.ended shouldBe 0
            report.ecus.map { it.failure }.distinct() shouldBe listOf(ChargingCheckUseCase.NO_CONNECTION)
        }
    })
