package lu.fisch.canze.domain.ddt

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

class DdtBrowserUseCaseTest :
    ShouldSpec({
        val read = DdtRequest("Lecture km", "220201", "620201", received = listOf(DdtItem("km", 4)))
        val km = DdtData("km", bits = 16, scaled = true, unit = "km")
        val ecu = DdtEcu("TDB", EcuAddress("TDB", 0x743, 0x763), requests = listOf(read), data = mapOf("km" to km))

        should("tell reads from commands") {
            read.isRead shouldBe true
            DdtRequest("Lecture ident", "2180", "6180").isRead shouldBe true
            DdtRequest("Ecriture", "2e0201", "6e0201").isRead shouldBe false
            DdtRequest("Reset", "1101", "5101").isRead shouldBe false
            DdtRequest("Lecture marquee manuelle", "220201", "620201", manual = true).isRead shouldBe false
            DdtRequest("Vide", "", "").isRead shouldBe false
        }

        should("open a session and decode the answer") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, "50c0")] = ObdResponse.Data("50c0")
            obd.answers[FrameId(0x763, "620201")] = ObdResponse.Data("6202013a98")

            DdtBrowserUseCase(DdtRequestUseCase(obd)).read(ecu, read) shouldBe DdtReading.Values(mapOf("km" to DdtValue.Number(15_000.0, "km")))
        }

        should("stop at a refused session") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, "50c0")] = ObdResponse.Data("7f1012")

            (DdtBrowserUseCase(DdtRequestUseCase(obd)).read(ecu, read) as DdtReading.Failed).reason.startsWith("session") shouldBe true
            obd.requests shouldBe listOf(FrameId(0x763, "50c0"))
        }

        should("never send a command") {
            shouldThrow<IllegalArgumentException> {
                DdtBrowserUseCase(DdtRequestUseCase(FakeObdRepository())).read(ecu, DdtRequest("Ecriture", "2e0201", "6e0201"))
            }
        }
    })
