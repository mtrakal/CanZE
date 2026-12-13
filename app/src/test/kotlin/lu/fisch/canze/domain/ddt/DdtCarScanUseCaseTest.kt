package lu.fisch.canze.domain.ddt

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

class DdtCarScanUseCaseTest :
    ShouldSpec({
        // identification answers read from a ZOE phase 1
        val tcuAnswer = "6180383832385215425432373337305216070600000002010088"
        val tcu = EcuIdent("21", "BT2", "1607", "0600")
        val tdbAnswer = "6180383138315228303230313335305206010a00070002010088"
        val tdb = EcuIdent("40", "020", "0601", "0A00")

        context("the identification") {
            should("be read as DDT4All reads it") {
                EcuIdent.parse(tcuAnswer) shouldBe tcu
                EcuIdent.parse(tdbAnswer) shouldBe tdb
            }

            should("be no identification for another or a short answer") {
                EcuIdent.parse("62f190").shouldBeNull()
                EcuIdent.parse("6180383832").shouldBeNull()
            }

            should("compare as DDT4All does, without blanks, case and leading zeros") {
                tdb.sameAs(EcuIdent("040", " 020", "0601", "0a00")) shouldBe true
                tdb.closeness(tdb) shouldBe EcuIdent.EXACT
                tdb.closeness(tdb.copy(soft = "0700")) shouldBe EcuIdent.EXACT - 1
                tdb.closeness(EcuIdent("4", "231", "014A", "0800")) shouldBe 0
            }
        }

        context("the scan") {
            should("read the ECUs that answer, by their DDT address") {
                val obd = FakeObdRepository()
                obd.answers[FrameId(0x7da, DdtCarScanUseCase.IDENTIFICATION)] = ObdResponse.Data(tcuAnswer)
                obd.answers[FrameId(0x763, DdtCarScanUseCase.IDENTIFICATION)] = ObdResponse.Data(tdbAnswer)

                DdtCarScanUseCase(obd).scan() shouldBe mapOf("77" to tcu, "51" to tdb)
                obd.requests.size shouldBe DdtCarScanUseCase.PH1_ECUS.size
            }
        }

        context("the entries that fit the car") {
            val exact = DdtArchiveEntry("TCU_v3.3.json", projects = listOf("x10"), address = "77", idents = listOf(tcu))
            val olderTcu = DdtArchiveEntry("TCU_v3.2.json", projects = listOf("x10"), address = "77", idents = listOf(tcu.copy(soft = "1500")))
            val tdbClose = DdtArchiveEntry("TdB_1.json", projects = listOf("x10"), address = "51", idents = listOf(tdb.copy(version = "0B00")))
            val tdbFar = DdtArchiveEntry("TdB_2.json", projects = listOf("x10"), address = "51", idents = listOf(EcuIdent("40", "999", "0100", "0100")))
            val tdbOtherCar = DdtArchiveEntry("TdB_x52.json", projects = listOf("x52"), address = "51", idents = listOf(tdb.copy(version = "0C00")))
            val notInCar = DdtArchiveEntry("ABS.json", projects = listOf("x10"), address = "28", idents = listOf(tdb))
            val entries = listOf(exact, olderTcu, tdbClose, tdbFar, tdbOtherCar, notInCar)

            should("be the exact ones, else the closest ZOE ones of each ECU of the car") {
                carMatches(entries, mapOf("77" to tcu, "51" to tdb)) shouldBe mapOf(
                    exact.file to CarMatch.EXACT,
                    tdbClose.file to CarMatch.CLOSE,
                )
            }

            should("leave out an ECU whose entries are nothing like it") {
                carMatches(entries, mapOf("51" to EcuIdent("4", "231", "014A", "0800"))) shouldBe emptyMap()
            }
        }
    })
