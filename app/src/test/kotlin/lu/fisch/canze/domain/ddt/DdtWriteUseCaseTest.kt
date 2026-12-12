package lu.fisch.canze.domain.ddt

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import lu.fisch.canze.domain.expert.MemoryExpertBackups
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

class DdtWriteUseCaseTest :
    ShouldSpec({
        val read = DdtRequest("Lecture Config", "220100", "620100", received = listOf(DdtItem("Distance", 4), DdtItem("Langue", 5)))
        val write = DdtRequest("Ecriture Config", "2e01000000", "6e0100", sentItems = listOf(DdtItem("Distance", 4), DdtItem("Langue", 5)), manual = true)
        val reset = DdtRequest("Reset", "1101", "5101", manual = true)
        val ecu = DdtEcu(
            "TdB",
            EcuAddress("TDB", 0x743, 0x763),
            requests = listOf(read, write, reset),
            data = mapOf(
                "Distance" to DdtData("Distance", list = mapOf(0L to "Km", 16L to "Miles")),
                "Langue" to DdtData("Langue", list = mapOf(1L to "FR", 2L to "CS")),
            ),
        )
        val session = FrameId(0x763, "50c0")

        fun obd() = FakeObdRepository().apply {
            answers[session] = ObdResponse.Data("50c0")
            answers[FrameId(0x763, "620100")] = ObdResponse.Data("6201001002")
        }

        should("find the read request of a write") {
            val writer = DdtWriteUseCase(DdtRequestUseCase(FakeObdRepository()), MemoryExpertBackups())

            writer.backupRequest(ecu, write) shouldBe read
            writer.backupRequest(ecu, reset).shouldBeNull()
            writer.backupRequest(ecu, write.copy(sentItems = listOf(DdtItem("Autre", 4)))).shouldBeNull()
        }

        should("back up, write the changed value with the others as they are, and read back") {
            val obd = obd()
            obd.answers[FrameId(0x763, "6e01001001")] = ObdResponse.Data("6e0100")
            val backups = MemoryExpertBackups()

            val result = DdtWriteUseCase(DdtRequestUseCase(obd), backups, now = { 1L })
                .write(ecu, write, mapOf("Langue" to DdtValue.Listed(1, "FR")))
                .shouldBeInstanceOf<DdtWriteResult.Done>()

            obd.requests shouldBe listOf(session, FrameId(0x763, "620100"), FrameId(0x763, "6e01001001"), FrameId(0x763, "620100"))
            result.backup.values shouldBe mapOf("Distance" to DdtValue.Listed(16, "Miles"), "Langue" to DdtValue.Listed(2, "CS"))
            backups.list().single().before shouldBe "6201001002"
            backups.list().single().after shouldBe "2e01001001"
        }

        should("write nothing without a backup") {
            val obd = FakeObdRepository()
            obd.answers[session] = ObdResponse.Data("50c0")
            obd.answers[FrameId(0x763, "620100")] = ObdResponse.Data("7f2231")
            val backups = MemoryExpertBackups()

            DdtWriteUseCase(DdtRequestUseCase(obd), backups).write(ecu, write, emptyMap()).shouldBeInstanceOf<DdtWriteResult.Failed>()

            obd.requests shouldBe listOf(session, FrameId(0x763, "620100"))
            backups.list() shouldBe emptyList()
        }

        should("write the backup back and mark it restored") {
            val obd = obd()
            obd.answers[FrameId(0x763, "6e01001001")] = ObdResponse.Data("6e0100")
            obd.answers[FrameId(0x763, "6e01001002")] = ObdResponse.Data("6e0100")
            val backups = MemoryExpertBackups()
            val writer = DdtWriteUseCase(DdtRequestUseCase(obd), backups)
            val done = writer.write(ecu, write, mapOf("Langue" to DdtValue.Listed(1, "FR"))).shouldBeInstanceOf<DdtWriteResult.Done>()

            writer.restorable(ecu, done.backup.record) shouldBe write
            writer.restore(ecu, done.backup.record).shouldBeNull()

            obd.requests.last() shouldBe FrameId(0x763, "6e01001002")
            backups.list().single().restored shouldBe true
        }

        should("restore nothing with the definition of another ECU") {
            val obd = obd()
            obd.answers[FrameId(0x763, "6e01001001")] = ObdResponse.Data("6e0100")
            val writer = DdtWriteUseCase(DdtRequestUseCase(obd), MemoryExpertBackups())
            val record = writer.write(ecu, write, mapOf("Langue" to DdtValue.Listed(1, "FR"))).shouldBeInstanceOf<DdtWriteResult.Done>().backup.record
            val other = ecu.copy(name = "Other")
            val sent = obd.requests.size

            writer.restorable(other, record).shouldBeNull()
            writer.restore(other, record).orEmpty().startsWith("the backup is not from") shouldBe true
            obd.requests.size shouldBe sent
        }
    })
