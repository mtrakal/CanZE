package lu.fisch.canze.domain.reports

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

/** The reports request each frame once from its ECU and decode the values as the field CSV files say. */
class ServiceReportsUseCaseTest :
    ShouldSpec({
        fun FakeObdRepository.answer(canId: Int, hex: String) {
            answers[FrameId(canId, hex.take(if (hex.startsWith("62")) 6 else 4))] = ObdResponse.Data(hex)
        }

        context("RawField") {
            should("read the bits highest first, offset before resolution") {
                RawField(ServiceReportsUseCase.EVC, "622006", 24, 47).decode("622006014a5c") shouldBe 84_572.0
                RawField(ServiceReportsUseCase.EVC, "622005", 24, 39, 0.01).decode("6220050514") shouldBe (13.0 plusOrMinus 1e-9)
                RawField(ServiceReportsUseCase.LBC, "6104", 4, 7, offset = 2).decode("6104") shouldBe -1.0
                RawField(ServiceReportsUseCase.EVC, "623024", 24, 31, 0.1, -40).decode("6230248c") shouldBe (18.0 plusOrMinus 1e-9)
            }

            should("give NaN for a short or broken answer") {
                RawField(ServiceReportsUseCase.EVC, "622006", 24, 47).decode("622006014a").isNaN() shouldBe true
                RawField(ServiceReportsUseCase.EVC, "622006", 24, 31).decode("622006zz").isNaN() shouldBe true
            }
        }

        should("build the battery report from the LBC and EVC frames") {
            val obd = FakeObdRepository()
            // 62 cells of 4.012 V, then 34 cells of 4.050 V and two empty slots
            obd.answer(0x7bb, "6141" + "0fac".repeat(62))
            obd.answer(0x7bb, "6142" + "0fd2".repeat(33) + "0fe0" + "0000".repeat(2))
            // byte 2: cell 1, byte 3: cells 9 and 16, byte 13: cell 96
            obd.answer(0x7bb, "6107" + "80" + "81" + "00".repeat(9) + "01")
            obd.answer(0x7ec, "6232065c")
            obd.answer(0x7bb, "6161" + "0".repeat(20) + "014a5c" + "00003650")

            val report = ServiceReportsUseCase(obd).battery()

            report.stateOfHealth shouldBe 92.0
            report.sohVerdict shouldBe SohVerdict.GOOD
            report.cells shouldHaveSize 96
            report.cellMin shouldBe (4.012 plusOrMinus 1e-9)
            report.cellMax shouldBe (4.064 plusOrMinus 1e-9)
            report.spreadMv shouldBe (52.0 plusOrMinus 1e-6)
            report.spreadVerdict shouldBe SpreadVerdict.ACCEPTABLE
            report.balancingCells shouldBe 4
            report.batteryKm shouldBe 84_572.0
            report.lifetimeKwh shouldBe 13_904.0
            report.realSoc.isNaN() shouldBe true
            report.serial shouldBe ""
            // one request per frame
            obd.requests.count { it == FrameId(0x7bb, "6141") } shouldBe 1
            obd.requests.count { it == FrameId(0x7bb, "6161") } shouldBe 1
        }

        should("leave out a negative answer") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x7ec, "622005")] = ObdResponse.Data("7f2231")
            obd.answer(0x7ec, "62302464")

            val report = ServiceReportsUseCase(obd).aux()

            report.voltage.isNaN() shouldBe true
            report.verdict shouldBe AuxVerdict.UNKNOWN
            report.dcDcVoltage shouldBe (14.0 plusOrMinus 1e-9)
        }

        should("open the cluster session before reading its odometer") {
            val obd = FakeObdRepository()
            obd.answer(0x7ec, "622006014a5c")
            obd.answer(0x763, "62020600014a5c")
            obd.answer(0x763, "62010410")

            val report = ServiceReportsUseCase(obd).odometer()

            report.evcKm shouldBe 84_572.0
            report.clusterKm shouldBe 84_572.0
            report.miles shouldBe true
            report.verdict shouldBe OdometerVerdict.AGREE
            val tdb = obd.requests.filter { it.canId == 0x763 }
            tdb.first() shouldBe FrameId(0x763, "50c0")
            tdb.count { it.responseId == "50c0" } shouldBe 1
        }
    })
