package lu.fisch.canze.domain.ddt

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

/** Requests are built from their template and values; answers are checked and decoded. */
class DdtRequestUseCaseTest :
    ShouldSpec({
        val unit = DdtData("Distance", list = mapOf(0L to "Km", 16L to "Miles"))
        val read = DdtRequest("DataRead.Distance", "220104", "620104", 4, received = listOf(DdtItem("Distance", 4)))
        val write = DdtRequest("DataWrite.Distance", "2e010400", "6e0104", 3, sentItems = listOf(DdtItem("Distance", 4)), manual = true)
        val ecu = DdtEcu("TdB", EcuAddress("TdB", 0x743, 0x763), requests = listOf(read, write), data = mapOf("Distance" to unit))

        should("send the read and decode its answer") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, "620104")] = ObdResponse.Data("62010410")
            val ddt = DdtRequestUseCase(obd)

            val answer = ddt.send(ecu, read).shouldBeInstanceOf<DdtAnswer.Done>()

            ddt.values(ecu, read, answer.bytes) shouldBe mapOf("Distance" to DdtValue.Listed(16, "Miles"))
        }

        should("put the values into the request template") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, "6e010410")] = ObdResponse.Data("6e0104")

            DdtRequestUseCase(obd).send(ecu, write, mapOf("Distance" to DdtValue.Listed(16, "Miles"))).shouldBeInstanceOf<DdtAnswer.Done>()

            obd.requests.single() shouldBe FrameId(0x763, "6e010410")
        }

        should("fail on a negative, foreign or short answer") {
            val obd = FakeObdRepository()
            val ddt = DdtRequestUseCase(obd)

            obd.answers[FrameId(0x763, "620104")] = ObdResponse.Data("7f2231")
            ddt.send(ecu, read) shouldBe DdtAnswer.Failed("refused (7f2231: request out of range)")
            obd.answers[FrameId(0x763, "620104")] = ObdResponse.Data("620105ff")
            ddt.send(ecu, read) shouldBe DdtAnswer.Failed("unexpected answer 620105ff")
            obd.answers[FrameId(0x763, "620104")] = ObdResponse.Data("620104")
            ddt.send(ecu, read) shouldBe DdtAnswer.Failed("4 bytes expected: 620104")
        }

        should("refuse a value the data can't hold") {
            DdtRequestUseCase(FakeObdRepository()).build(ecu, write, mapOf("Distance" to DdtValue.Text("x"))) shouldBe null
        }
    })
