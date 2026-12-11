package lu.fisch.canze.domain.expert

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest

/** Session, read, backup, write and read-back against a simulated TCU and R-Link. */
class ExpertConfigUseCaseTest :
    ShouldSpec({
        val tcu = ExpertFunctions.TCU_SERVICES
        val rlink = ExpertFunctions.R_LINK_PROJECTION

        class Fixture(function: ExpertFunction = tcu, record: String = "5500200000") {
            val ecu = FakeEcu(function.ecu, mapOf(function.did to record))
            val backups = MemoryExpertBackups()
            val useCase = ExpertConfigUseCase(ecu, backups) { 1_000L }
        }

        should("start a session and read the record") {
            runTest {
                val f = Fixture()

                f.useCase.read(tcu) shouldBe ExpertResult.Done(listOf(0x55, 0x00, 0x20, 0x00, 0x00))
                f.ecu.requests shouldBe listOf("50c0", "626c6f")
            }
        }

        should("refuse a record shorter than the function's") {
            runTest {
                val f = Fixture(record = "5500")

                (f.useCase.read(tcu) as ExpertResult.Failed).reason shouldContain "5 bytes expected"
            }
        }

        should("name the negative response code") {
            runTest {
                val f = Fixture()
                f.ecu.refuse["626c6f"] = "7f2233"

                (f.useCase.read(tcu) as ExpertResult.Failed).reason shouldContain "security access denied"
            }
        }

        should("keep a backup, write only the changed bits and verify them") {
            runTest {
                val f = Fixture()

                val result = f.useCase.write(tcu, mapOf(ExpertFunctions.CHARGE_INHIBITION to 1))

                val backup = f.backups.entries.single()
                result shouldBe ExpertResult.Done(listOf(0x55, 0x00, 0x10, 0x00, 0x00), backup)
                f.ecu.requests shouldBe listOf("50c0", "626c6f", "6e6c6f5500100000", "626c6f")
                backup.before shouldBe "5500200000"
                backup.after shouldBe "5500100000"
                backup.ecu shouldBe tcu.ecu
            }
        }

        should("not write settings that are not writable") {
            runTest {
                val f = Fixture()

                f.useCase.write(tcu, mapOf("remote_hvac" to 2)) shouldBe ExpertResult.Done(listOf(0x55, 0x00, 0x20, 0x00, 0x00))
                f.ecu.requests shouldBe listOf("50c0", "626c6f")
                f.backups.entries.shouldBeEmpty()
            }
        }

        should("not write without a session") {
            runTest {
                val f = Fixture()
                f.ecu.session = false

                f.useCase.write(tcu, mapOf(ExpertFunctions.CHARGE_INHIBITION to 1)).shouldBeInstanceOf<ExpertResult.Failed>()
                f.ecu.requests shouldBe listOf("50c0")
                f.backups.entries.shouldBeEmpty()
            }
        }

        should("report a refused write, the backup kept") {
            runTest {
                val f = Fixture(rlink, "24")
                f.ecu.refuse["6e6c1c"] = "7f2e22"

                val result = f.useCase.write(rlink, mapOf(ExpertFunctions.ANDROID_AUTO to 1))

                (result as ExpertResult.Failed).reason shouldContain "conditions not correct"
                f.backups.entries.single().after shouldBe "64"
                f.ecu.records["6c1c"] shouldBe "24"
            }
        }

        should("report a write the ECU did not keep") {
            runTest {
                val f = Fixture(rlink, "24")
                f.ecu.keep = true

                (f.useCase.write(rlink, mapOf(ExpertFunctions.ANDROID_AUTO to 1)) as ExpertResult.Failed).reason shouldContain "kept 24 instead of 64"
            }
        }

        should("write a backup back and mark it restored") {
            runTest {
                val f = Fixture(rlink, "24")
                f.useCase.write(rlink, mapOf(ExpertFunctions.ANDROID_AUTO to 1))

                f.useCase.restore(f.backups.entries.single()) shouldBe ExpertResult.Done(listOf(0x24))
                f.ecu.records["6c1c"] shouldBe "24"
                f.backups.entries.single().restored shouldBe true
            }
        }
    })
