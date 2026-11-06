package lu.fisch.canze.domain.firmware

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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirmwareUseCaseTest {
    private val obd = FakeObdRepository()
    private val frames = FakeFrameDefinitions()
    private val poller = FakePollerControl()
    private val dump = FakeFirmwareDump()
    private val messages = RecordingUserMessages()
    private val debug = mutableListOf<String>()
    private val logger = RecordingLogger()

    private val evc = FirmwareEcu("EVC", "Electric Vehicle Controller EVC", 0x7ec, false, "5003")
    private val bcb = FirmwareEcu("BCB", "Battery Charger Block", 0x793, true, "5003")

    private fun useCase(definitions: FirmwareDefinitions = FakeFirmwareDefinitions(listOf(evc)), now: Long = 0) =
        FirmwareUseCase(obd, frames, definitions, poller, dump, messages, { debug += it }, logger) { now }

    private fun number(from: Int, to: Int, value: Double) = FrameField(from, to, false, "", value)

    private fun text(from: Int, to: Int, value: String) = FrameField(from, to, true, value, Double.NaN)

    private fun answer(frame: FrameId) {
        obd.answers[frame] = ObdResponse.Data("61" + frame.responseId)
    }

    @Test
    fun readOne_identificationFrame() = runTest {
        val identification = FrameId(0x7ec, "6180")
        frames.define(identification, number(24, 39, 1.0), number(56, 63, 0x0A.toDouble()), text(64, 127, "CONTI"), number(128, 143, 0x1234.toDouble()), number(144, 159, 0xBEEF.toDouble()))
        answer(identification)
        val shown = mutableMapOf<VersionSlot, String>()

        useCase().readOne(evc) { slot, text -> shown[slot] = text }

        assertEquals(listOf(identification), obd.requests)
        assertEquals("EVC, diagVersion:0A", shown[VersionSlot.DIAG_VERSION])
        assertEquals("EVC, supplier:CONTI", shown[VersionSlot.SUPPLIER])
        assertEquals("EVC, soft:1234", shown[VersionSlot.SOFT])
        assertEquals("EVC, version:BEEF", shown[VersionSlot.VERSION])
        assertEquals(listOf("7ec.6180"), debug)
        assertTrue(logger.contains('D', "msg:616180"))
    }

    @Test
    fun readOne_opensTheSessionFirst() = runTest {
        val session = FrameId(0x793, "5003")
        frames.define(session)
        frames.define(FrameId(0x793, "6180"))

        useCase().readOne(bcb) { _, _ -> }

        assertEquals(listOf(session, FrameId(0x793, "6180")), obd.requests)
    }

    @Test
    fun readOne_secondApproach_oneRequestPerValue() = runTest {
        for (id in listOf("62f1a0", "62f18a", "62f194", "62f195")) {
            frames.define(FrameId(0x7ec, id), number(24, 31, 0x42.toDouble()))
            answer(FrameId(0x7ec, id))
        }
        val shown = mutableMapOf<VersionSlot, String>()

        useCase().readOne(evc) { slot, text -> shown[slot] = text }

        assertEquals(4, obd.requests.size)
        // the old labels, with the double colon of soft and version
        assertEquals("EVC, diagVersion:42", shown[VersionSlot.DIAG_VERSION])
        assertEquals("EVC, supplier:42", shown[VersionSlot.SUPPLIER])
        assertEquals("EVC, soft::42", shown[VersionSlot.SOFT])
        assertEquals("EVC, version::42", shown[VersionSlot.VERSION])
        assertEquals("Frame for this ECU 7EC.6180 not found", debug.first())
    }

    @Test
    fun readOne_anErrorGoesToTheDebugLine() = runTest {
        frames.define(FrameId(0x7ec, "6180"), number(56, 63, 1.0))
        val shown = mutableMapOf<VersionSlot, String>()

        useCase().readOne(evc) { slot, text -> shown[slot] = text }

        assertTrue(shown.isEmpty())
        assertEquals(listOf("7ec.6180", "no answer"), debug)
    }

    @Test
    fun start_stopsThePoller() = runTest {
        useCase().start()
        assertEquals(listOf("stop"), poller.calls)
    }

    @Test
    fun dumpAll_writesEveryReachableEcu() = runTest {
        val gateway = FirmwareEcu("GW", "Gateway", 0x800, false, "")
        val extended = FirmwareEcu("EXT", "Extended", 0x18daf1d2, false, "")
        val none = FirmwareEcu("NONE", "Not reachable", 0, false, "")
        val identification = FrameId(0x7ec, "6180")
        frames.define(identification, number(56, 63, 0x0A.toDouble()))
        answer(identification)
        val definitions = FakeFirmwareDefinitions(listOf(evc), listOf(none, evc, gateway, extended))
        var started = false
        val useCase = useCase(definitions)

        val finished = useCase.dumpAll(FirmwareKind.FIRMWARE) { started = true }

        assertTrue(finished)
        assertTrue(started)
        assertEquals(listOf("initDevice"), poller.calls)
        assertEquals(listOf("ECU, Version Type, Version data", "EVC, diagVersion:0A"), dump.lines)
        // 0x7ec and the extended id are looked up (the latter has no frames), 0 and 0x800 are not
        assertEquals(listOf(identification), obd.requests)
        assertTrue(debug.contains("Frame for this ECU 18DAF1D2.62f195 not found"))
        assertFalse(debug.any { it.contains(" 800.") || it.contains(" 0.") })
        assertEquals(1, dump.closed)
        assertEquals(listOf<UserMessage>(UserMessage.Text("Done.")), messages.messages)
        assertTrue(useCase.dumpInProgress) // as the activity: stays set after the dump
        assertTrue(definitions.calls.isEmpty())
    }

    @Test
    fun dumpAll_testScreensLoadTheOtherCar() = runTest {
        val definitions = FakeFirmwareDefinitions()

        useCase(definitions).dumpAll(FirmwareKind.TWINGO) {}
        useCase(definitions).dumpAll(FirmwareKind.TWIZY) {}

        assertEquals(listOf("loadAssets Twingo_3_Ph2/", "loadAssets Twizy/"), definitions.calls)
    }

    @Test
    fun dumpAll_stopsWhenTheDongleDoesNotInitialise() = runTest {
        poller.initialises = false
        val useCase = useCase()

        assertFalse(useCase.dumpAll(FirmwareKind.FIRMWARE) {})

        assertEquals(0, dump.opened)
        assertFalse(useCase.dumpInProgress)
    }

    @Test
    fun dumpAll_withoutStorage_queriesButWritesNothing() = runTest {
        dump.opens = false
        val useCase = useCase()

        assertTrue(useCase.dumpAll(FirmwareKind.FIRMWARE) {})

        assertTrue(dump.lines.isEmpty())
        assertEquals(0, dump.closed)
        assertTrue(messages.messages.isEmpty())
        assertFalse(useCase.dumpInProgress)
    }

    @Test
    fun finish_reloadsAndRestartsThePoller() = runTest {
        val definitions = FakeFirmwareDefinitions()
        useCase(definitions).finish(FirmwareKind.FIRMWARE)
        useCase(definitions).finish(FirmwareKind.TWINGO)

        assertEquals(listOf("loadCar ecus=false", "loadCar ecus=true"), definitions.calls)
        assertEquals(listOf("restart", "restart"), poller.calls)
    }

    @Test
    fun finish_afterADump_onlyTheTwizyScreenSaysDoneAgain() = runTest {
        for (kind in FirmwareKind.entries) {
            val useCase = useCase(FakeFirmwareDefinitions())
            useCase.dumpAll(kind) {}
            val before = messages.messages.size
            useCase.finish(kind)
            assertEquals(kind.name, if (kind == FirmwareKind.TWIZY) 1 else 0, messages.messages.size - before)
        }
    }

    @Test
    fun keepAlive_pokesTheGatewayEvery3sOnAPh2() = runTest {
        val definitions = FakeFirmwareDefinitions(listOf(evc), listOf(evc, evc), isPh2 = true, pokeSecureGateway = true)
        frames.define(FirmwareUseCase.GATEWAY)

        useCase(definitions, now = 1000).dumpAll(FirmwareKind.FIRMWARE) {}

        // opened once before the loop, then once (the second ECU is within the 3 s)
        assertEquals(2, obd.requests.count { it == FirmwareUseCase.GATEWAY })
    }

    @Test
    fun versionText_asSetSoftwareValue() {
        assertEquals("X:0F", FirmwareUseCase.versionText(number(0, 7, 15.0), "X"))
        assertEquals("X:000F", FirmwareUseCase.versionText(number(0, 8, 15.0), "X"))
        assertEquals("X:abc", FirmwareUseCase.versionText(text(0, 7, "abc"), "X"))
        assertEquals("X:00", FirmwareUseCase.versionText(number(0, 7, Double.NaN), "X"))
    }
}
