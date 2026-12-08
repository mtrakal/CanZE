package lu.fisch.canze.domain.firmware

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import lu.fisch.canze.domain.logging.RecordingLogger
import lu.fisch.canze.domain.messages.RecordingUserMessages
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.obd.FakeFrameDefinitions
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FakePollerControl
import lu.fisch.canze.domain.obd.FrameField
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

/** The requests and texts of `FirmwareActivity`, against fakes of the repository and the definitions. */
class FirmwareUseCaseTest :
    ShouldSpec({
        val evc = FirmwareEcu("EVC", "Electric Vehicle Controller EVC", 0x7ec, false, "5003")
        val bcb = FirmwareEcu("BCB", "Battery Charger Block", 0x793, true, "5003")

        /** Fresh fakes for every test. */
        class Fixture(val definitions: FirmwareDefinitions = FakeFirmwareDefinitions(listOf(evc)), now: Long = 0) {
            val obd = FakeObdRepository()
            val frames = FakeFrameDefinitions()
            val poller = FakePollerControl()
            val dump = FakeFirmwareDump()
            val messages = RecordingUserMessages()
            val debug = mutableListOf<String>()
            val logger = RecordingLogger()
            val useCase = FirmwareUseCase(obd, frames, definitions, poller, dump, messages, { debug += it }, logger) { now }

            fun answer(frame: FrameId) {
                obd.answers[frame] = ObdResponse.Data("61" + frame.responseId)
            }
        }

        fun number(from: Int, to: Int, value: Double) = FrameField(from, to, false, "", value)

        fun text(from: Int, to: Int, value: String) = FrameField(from, to, true, value, Double.NaN)

        should("read the versions from the identification frame") {
            runTest {
                val f = Fixture()
                val identification = FrameId(0x7ec, "6180")
                f.frames.define(
                    identification,
                    number(24, 39, 1.0),
                    number(56, 63, 0x0A.toDouble()),
                    text(64, 127, "CONTI"),
                    number(128, 143, 0x1234.toDouble()),
                    number(144, 159, 0xBEEF.toDouble()),
                )
                f.answer(identification)
                val shown = mutableMapOf<VersionSlot, String>()

                f.useCase.readOne(evc) { slot, text -> shown[slot] = text }

                f.obd.requests shouldBe listOf(identification)
                shown shouldBe mapOf(
                    VersionSlot.DIAG_VERSION to "EVC, diagVersion:0A",
                    VersionSlot.SUPPLIER to "EVC, supplier:CONTI",
                    VersionSlot.SOFT to "EVC, soft:1234",
                    VersionSlot.VERSION to "EVC, version:BEEF",
                )
                f.debug shouldBe listOf("7ec.6180")
                f.logger.contains('D', "msg:616180") shouldBe true
            }
        }

        should("open the diagnostic session first") {
            runTest {
                val f = Fixture()
                val session = FrameId(0x793, "5003")
                f.frames.define(session)
                f.frames.define(FrameId(0x793, "6180"))

                f.useCase.readOne(bcb) { _, _ -> }

                f.obd.requests shouldBe listOf(session, FrameId(0x793, "6180"))
            }
        }

        should("ask for each value on its own without an identification frame") {
            runTest {
                val f = Fixture()
                for (id in listOf("62f1a0", "62f18a", "62f194", "62f195")) {
                    f.frames.define(FrameId(0x7ec, id), number(24, 31, 0x42.toDouble()))
                    f.answer(FrameId(0x7ec, id))
                }
                val shown = mutableMapOf<VersionSlot, String>()

                f.useCase.readOne(evc) { slot, text -> shown[slot] = text }

                f.obd.requests.size shouldBe 4
                // the old labels, with the double colon of soft and version
                shown shouldBe mapOf(
                    VersionSlot.DIAG_VERSION to "EVC, diagVersion:42",
                    VersionSlot.SUPPLIER to "EVC, supplier:42",
                    VersionSlot.SOFT to "EVC, soft::42",
                    VersionSlot.VERSION to "EVC, version::42",
                )
                f.debug.first() shouldBe "Frame for this ECU 7EC.6180 not found"
            }
        }

        should("show an error on the debug line") {
            runTest {
                val f = Fixture()
                f.frames.define(FrameId(0x7ec, "6180"), number(56, 63, 1.0))
                val shown = mutableMapOf<VersionSlot, String>()

                f.useCase.readOne(evc) { slot, text -> shown[slot] = text }

                shown shouldBe emptyMap()
                f.debug shouldBe listOf("7ec.6180", "no answer")
            }
        }

        should("stop the poller when the screen opens") {
            runTest {
                val f = Fixture()
                f.useCase.start()
                f.poller.calls shouldBe listOf("stop")
            }
        }

        should("write every reachable ECU to the dump") {
            runTest {
                val gateway = FirmwareEcu("GW", "Gateway", 0x800, false, "")
                val extended = FirmwareEcu("EXT", "Extended", 0x18daf1d2, false, "")
                val none = FirmwareEcu("NONE", "Not reachable", 0, false, "")
                val definitions = FakeFirmwareDefinitions(listOf(evc), listOf(none, evc, gateway, extended))
                val f = Fixture(definitions)
                val identification = FrameId(0x7ec, "6180")
                f.frames.define(identification, number(56, 63, 0x0A.toDouble()))
                f.answer(identification)
                var started = false

                f.useCase.dumpAll(FirmwareKind.FIRMWARE) { started = true } shouldBe true

                started shouldBe true
                f.poller.calls shouldBe listOf("initDevice")
                f.dump.lines shouldBe listOf("ECU, Version Type, Version data", "EVC, diagVersion:0A")
                // 0x7ec and the extended id are looked up (the latter has no frames), 0 and 0x800 are not
                f.obd.requests shouldBe listOf(identification)
                f.debug shouldContain "Frame for this ECU 18DAF1D2.62f195 not found"
                f.debug.none { it.contains(" 800.") || it.contains(" 0.") } shouldBe true
                f.dump.closed shouldBe 1
                f.messages.messages shouldBe listOf<UserMessage>(UserMessage.Text("Done."))
                f.useCase.dumpInProgress shouldBe true // as the activity: stays set after the dump
                definitions.calls.shouldBeEmpty()
            }
        }

        should("load the other car's definitions on the test screens") {
            runTest {
                val definitions = FakeFirmwareDefinitions()

                Fixture(definitions).useCase.dumpAll(FirmwareKind.TWINGO) {}
                Fixture(definitions).useCase.dumpAll(FirmwareKind.TWIZY) {}

                definitions.calls shouldBe listOf("loadAssets Twingo_3_Ph2/", "loadAssets Twizy/")
            }
        }

        should("stop the dump when the dongle does not initialise") {
            runTest {
                val f = Fixture()
                f.poller.initialises = false

                f.useCase.dumpAll(FirmwareKind.FIRMWARE) {} shouldBe false

                f.dump.opened shouldBe 0
                f.useCase.dumpInProgress shouldBe false
            }
        }

        should("query but write nothing without storage") {
            runTest {
                val f = Fixture()
                f.dump.opens = false

                f.useCase.dumpAll(FirmwareKind.FIRMWARE) {} shouldBe true

                f.dump.lines.shouldBeEmpty()
                f.dump.closed shouldBe 0
                f.messages.messages.shouldBeEmpty()
                f.useCase.dumpInProgress shouldBe false
            }
        }

        should("reload the definitions and restart the poller when the screen closes") {
            runTest {
                val definitions = FakeFirmwareDefinitions()
                val firmware = Fixture(definitions)
                val twingo = Fixture(definitions)

                firmware.useCase.finish(FirmwareKind.FIRMWARE)
                twingo.useCase.finish(FirmwareKind.TWINGO)

                definitions.calls shouldBe listOf("loadCar ecus=false", "loadCar ecus=true")
                firmware.poller.calls shouldBe listOf("restart")
            }
        }

        should("say Done. again on close only on the Twizy screen") {
            runTest {
                for (kind in FirmwareKind.entries) {
                    val f = Fixture(FakeFirmwareDefinitions())
                    f.useCase.dumpAll(kind) {}
                    val before = f.messages.messages.size

                    f.useCase.finish(kind)

                    (f.messages.messages.size - before) shouldBe if (kind == FirmwareKind.TWIZY) 1 else 0
                }
            }
        }

        should("poke the gateway of a phase 2 every 3 s") {
            runTest {
                val f = Fixture(FakeFirmwareDefinitions(listOf(evc), listOf(evc, evc), isPh2 = true, pokeSecureGateway = true), now = 1000)
                f.frames.define(FirmwareUseCase.GATEWAY)

                f.useCase.dumpAll(FirmwareKind.FIRMWARE) {}

                // opened once before the loop, then once (the second ECU is within the 3 s)
                f.obd.requests.count { it == FirmwareUseCase.GATEWAY } shouldBe 2
            }
        }

        should("format the values as setSoftwareValue") {
            FirmwareUseCase.versionText(number(0, 7, 15.0), "X") shouldBe "X:0F"
            FirmwareUseCase.versionText(number(0, 8, 15.0), "X") shouldBe "X:000F"
            FirmwareUseCase.versionText(text(0, 7, "abc"), "X") shouldBe "X:abc"
            FirmwareUseCase.versionText(number(0, 7, Double.NaN), "X") shouldBe "X:00"
        }
    })
