package lu.fisch.canze.domain.tires

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import java.util.Locale
import kotlinx.coroutines.test.runTest
import lu.fisch.canze.domain.messages.RecordingUserMessages
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.obd.FakeFrameDefinitions
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FakePollerControl
import lu.fisch.canze.domain.obd.FrameField
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

/** Test double: the sets in [files]; a missing set cannot be accessed. */
class FakeTpmsSets : TpmsSets {
    val files = mutableMapOf<String, List<String>>()

    override fun load(set: String): TpmsSetResult = files[set]?.let { TpmsSetResult.Loaded(it) } ?: TpmsSetResult.CantAccess("_Tires$set.csv")

    override fun save(set: String, ids: List<String>): TpmsSetResult {
        files[set] = ids
        return TpmsSetResult.Saved
    }
}

class TpmsUseCaseTest :
    ShouldSpec({
        val bcm = 0x765
        val readIds = FrameId(bcm, "6171")

        class Fixture(fromId: Int = bcm) {
            val obd = FakeObdRepository()
            val frames = FakeFrameDefinitions()
            val poller = FakePollerControl()
            val sets = FakeTpmsSets()
            val messages = RecordingUserMessages()
            val pauses = mutableListOf<Long>()
            val useCase = TpmsUseCase(obd, frames, poller, sets, messages, { fromId }) { pauses += it }

            fun texts() = messages.messages.map { (it as UserMessage.Text).text }

            /** The BCM answers with these four ids. */
            fun sensors(vararg ids: Int) {
                frames.define(readIds, *ids.mapIndexed { i, id -> FrameField(24 * (i + 1), 24 * (i + 2) - 1, false, "", id.toDouble()) }.toTypedArray())
                obd.answers[readIds] = ObdResponse.Data("6171")
            }
        }

        should("read the ids with bit 23 set") {
            runTest {
                val f = Fixture()
                f.sensors(0x123456, 0x8ABCDE, 0x000001, 0x7FFFFF)

                f.useCase.read() shouldBe listOf("923456", "8ABCDE", "800001", "FFFFFF")
                f.texts() shouldBe listOf("TPMS sensors read")
            }
        }

        should("show zeros and the error when reading fails") {
            runTest {
                val f = Fixture()
                f.frames.define(readIds)

                f.useCase.read() shouldBe listOf("000000", "000000", "000000", "000000")
                f.texts() shouldBe listOf("Could not read TPMS sensors:no answer", "TPMS sensors read")
            }
        }

        should("not be available without a BCM or a dongle") {
            Fixture(fromId = 0).useCase.available shouldBe false
            Fixture().apply { poller.hasDevice = false }.useCase.available shouldBe false
            Fixture().useCase.available shouldBe true
        }

        should("write each valve and stop when the ids read back") {
            runTest {
                val f = Fixture()
                f.sensors(0x800001, 0x800002, 0x800003, 0x800004)
                for (valve in 1..4) {
                    val request = FrameId(bcm, String.format(Locale.ROOT, "7b5e%02x%06x", valve, 0x800000 + valve))
                    f.obd.answers[request] = ObdResponse.Data(request.responseId.orEmpty())
                }

                f.useCase.write(listOf("1", "2", "3", "4"))

                f.texts() shouldBe listOf(
                    "Wrote TPMS valve 0",
                    "Wrote TPMS valve 1",
                    "Wrote TPMS valve 2",
                    "Wrote TPMS valve 3",
                    "TPMS sensors written. Read again to verify",
                )
                f.pauses shouldBe List(4) { 250L }
            }
        }

        should("try three times, then give up") {
            runTest {
                val f = Fixture()
                f.frames.define(readIds)

                f.useCase.write(listOf("800001", "", "zz", "800004"))

                // "" and "zz" become -1, so FFFFFF after setting bit 23: four valves per try
                f.texts().count { it.startsWith("Could not write TPMS valve") } shouldBe 12
                f.texts().last() shouldBe "Failed to write all TPMS sensors"
                f.obd.requests.first() shouldBe FrameId(bcm, "7b5e01800001")
                f.obd.requests[1] shouldBe FrameId(bcm, "7b5e02ffffff")
            }
        }

        should("swap front and rear") {
            TpmsUseCase.swap(listOf("800001", "800002", "800003", "800004")) shouldBe listOf("800004", "800003", "800002", "800001")
        }

        should("load and save the sets") {
            val f = Fixture()
            f.useCase.save("A", listOf("1", "2", "3", "4"))

            f.useCase.load("A") shouldBe listOf("1", "2", "3", "4")
            f.useCase.load("B") shouldBe null
            f.texts() shouldBe listOf("Can't access file _TiresB.csv")
        }
    })
