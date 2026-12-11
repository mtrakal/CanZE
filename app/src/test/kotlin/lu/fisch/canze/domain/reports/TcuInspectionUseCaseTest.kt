package lu.fisch.canze.domain.reports

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.ddt.DdtRequestUseCase
import lu.fisch.canze.domain.ddt.DdtValue
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

/** The TCU is read with the DDT engine: texts and numbers at the positions of TCU_GEN2_V3.2. */
class TcuInspectionUseCaseTest :
    ShouldSpec({
        fun ascii(text: String) = text.map { "%02x".format(it.code) }.joinToString("")

        should("read the values the TCU has after waking it") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x7da, "50c0")] = ObdResponse.Data("50c0")
            obd.answers[FrameId(0x7da, "62f190")] = ObdResponse.Data("62f190" + ascii("VF1AG000000000001") + "0000")
            obd.answers[FrameId(0x7da, "626d49")] = ObdResponse.Data("626d49" + "01" + "0a000001")
            obd.answers[FrameId(0x7da, "62fd30")] = ObdResponse.Data("62fd30" + ascii("internet".padEnd(32, '\u0000')))

            val report = TcuInspectionUseCase(DdtRequestUseCase(obd)).inspect()

            report.reachable shouldBe true
            report.values["vin"] shouldBe DdtValue.Text("VF1AG000000000001")
            report.values["apn"] shouldBe DdtValue.Text("internet")
            report.values["ip"] shouldBe DdtValue.Raw(0x0a000001, "0A000001")
            report.values.keys shouldBe setOf("vin", "apn", "ip")
        }

        should("report a TCU that does not answer") {
            val obd = FakeObdRepository()

            val report = TcuInspectionUseCase(DdtRequestUseCase(obd)).inspect()

            report.reachable shouldBe false
            report.failure shouldBe "no answer"
            obd.requests.count { it.responseId == "50c0" } shouldBe 3
        }

        should("restart the TCU with an ECU reset") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x7da, "5101")] = ObdResponse.Data("5101")

            TcuInspectionUseCase(DdtRequestUseCase(obd)).reboot().shouldBeNull()
            obd.requests.last() shouldBe FrameId(0x7da, "5101")
        }
    })
