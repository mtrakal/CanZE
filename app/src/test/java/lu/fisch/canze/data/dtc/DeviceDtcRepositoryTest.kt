package lu.fisch.canze.data.dtc

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import lu.fisch.canze.actors.Ecu
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.dtc.Dtc
import lu.fisch.canze.domain.dtc.DtcClearResult
import lu.fisch.canze.domain.dtc.DtcFailure
import lu.fisch.canze.domain.dtc.DtcProblem
import lu.fisch.canze.domain.dtc.DtcProgress
import lu.fisch.canze.domain.dtc.DtcReadResult
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceDtcRepositoryTest {

    private class FakeDevice(var initialises: Boolean = true) : Device() {
        val calls = mutableListOf<String>()

        override val isConnected: Boolean
            get() = true

        override fun stopAndJoin() {
            calls += "stopAndJoin"
        }

        override fun initDevice(toughness: Int): Boolean {
            calls += "initDevice($toughness)"
            return initialises
        }

        override fun requestFreeFrame(frame: Frame): Message = throw UnsupportedOperationException()

        override fun requestIsoTpFrame(frame: Frame): Message = throw UnsupportedOperationException()

        override fun initDevice(toughness: Int, retries: Int) = false
    }

    private class FakeDefinitions(vararg ecus: Ecu) : EcuDefinitions {
        val all = ecus.toList()
        val fields = mutableSetOf<String>()
        val frames = mutableSetOf<FrameId>()
        var hasDefinitionFiles = true
        val calls = mutableListOf<String>()

        override fun diagnosableEcus() = all

        override fun findEcu(mnemonic: String) = all.firstOrNull { it.mnemonic == mnemonic }

        override fun loadEcu(ecu: Ecu, withDtcs: Boolean): Boolean {
            calls += "loadEcu ${ecu.mnemonic} dtcs=$withDtcs"
            return hasDefinitionFiles
        }

        override fun loadCar() {
            calls += "loadCar"
        }

        override fun hasField(sid: String) = sid in fields

        override fun hasFrame(frame: FrameId) = frame in frames

        override fun describe(code: String, flags: Int) = Dtc(code, "P$code", "description of $code", flags, "flags $flags")

        override val isPh2 = false
    }

    // EVC: no session needed, two DTC requests
    private val evc = Ecu("EVC", 1, "E", 0x7ec, 0x7e4, "EVC", "", "5902ff;5902aa", "5003", false)

    // BCB: needs a diagnostic session
    private val bcb = Ecu("BCB", 2, "E", 0x793, 0x792, "BCB", "", "5902ff", "5003", true)

    private val device = FakeDevice()
    private val obd = FakeObdRepository()
    private val definitions = FakeDefinitions(evc, bcb).apply {
        fields += listOf("7ec.5902ff.16", "7ec.5902aa.16", "7ec.54ffffff.0", "793.5902ff.16", "793.5003.0")
    }
    private var time = 0L
    private var applicationFieldsRegistered = 0
    private val repository = DeviceDtcRepository(
        { device }, obd, definitions, { applicationFieldsRegistered++ }, { time }, Dispatchers.Unconfined,
    )

    @Test
    fun ecus_areTheDiagnosableOnes() {
        assertEquals(listOf("EVC", "BCB"), repository.ecus().map { it.mnemonic })
    }

    @Test
    fun startDiagnostics_stopsThePoller() = runBlocking {
        assertTrue(repository.startDiagnostics())
        assertEquals(listOf("stopAndJoin"), device.calls)
    }

    @Test
    fun read_returnsTheTestedDtcsOfAllRequests() = runBlocking {
        // 59 02 ff + blocks of DTC (2 bytes), test (1 byte), flags (1 byte)
        obd.answers[FrameId(0x7ec, "5902ff")] = ObdResponse.Data("5902ff" + "c1178709" + "01234550" + "0abc")
        obd.answers[FrameId(0x7ec, "5902aa")] = ObdResponse.Data("5902aa" + "9a000108")

        val result = repository.read("EVC") as DtcReadResult.Read

        // 0123 45 with flags 0x50 was never tested; the trailing "0abc" is no complete block
        assertEquals(listOf("c11787", "9a0001"), result.dtcs.map { it.code })
        assertEquals(listOf(0x09, 0x08), result.dtcs.map { it.flags })
        assertEquals(emptyList<DtcProblem>(), result.problems)
        assertEquals(listOf("loadEcu EVC dtcs=true"), definitions.calls)
        assertEquals(listOf("initDevice(1)"), device.calls)
    }

    @Test
    fun read_reportsUnexpectedAnswersMissingFieldsAndBadBlocks() = runBlocking {
        definitions.fields -= "7ec.5902aa.16"
        definitions.hasDefinitionFiles = false
        obd.answers[FrameId(0x7ec, "5902ff")] = ObdResponse.Data("5902ff" + "c11787zz")

        val result = repository.read("EVC") as DtcReadResult.Read

        assertTrue(result.dtcs.isEmpty())
        assertEquals(
            listOf(
                DtcProblem.NoEcuDefinitions,
                DtcProblem.Uninterpretable("c11787zz", "For input string: \"zz\" under radix 16"),
                DtcProblem.NoRequestField("5902aa"),
            ),
            result.problems,
        )
    }

    @Test
    fun read_aNegativeAnswerIsAProblemNotAFailure() = runBlocking {
        obd.answers[FrameId(0x7ec, "5902ff")] = ObdResponse.Data("7f1931")

        val result = repository.read("EVC") as DtcReadResult.Read

        assertEquals(DtcProblem.UnexpectedAnswer("5902ff", "7f1931"), result.problems.first())
    }

    @Test
    fun read_failsWithoutEcuDongleOrSession() = runBlocking {
        assertEquals(DtcFailure.UnknownEcu, (repository.read("XYZ") as DtcReadResult.Failed).reason)

        device.initialises = false
        assertEquals(DtcFailure.InitFailed, (repository.read("EVC") as DtcReadResult.Failed).reason)

        device.initialises = true
        obd.answers[FrameId(0x793, "5003")] = ObdResponse.Data("7f1022")
        val noSession = repository.read("BCB") as DtcReadResult.Failed
        assertEquals(DtcFailure.InitFailed, noSession.reason)
        assertEquals(listOf(DtcProblem.SessionNotStarted("unexpected result [7f1022]")), noSession.problems)

        val noDevice = DeviceDtcRepository({ null }, obd, definitions, {}, { time }, Dispatchers.Unconfined)
        assertEquals(DtcFailure.NoConnection, (noDevice.read("EVC") as DtcReadResult.Failed).reason)
    }

    @Test
    fun read_withASession_opensItAndKeepsItAliveEvery3Seconds() = runBlocking {
        definitions.frames += FrameId(0x793, "5003")
        obd.answers[FrameId(0x793, "5003")] = ObdResponse.Data("5003")
        obd.answers[FrameId(0x793, "5902ff")] = ObdResponse.Data("5902ff")

        repository.read("BCB")

        // session start, an immediate keepalive (due since the start), then the request
        assertEquals(
            listOf(FrameId(0x793, "5003"), FrameId(0x793, "5003"), FrameId(0x793, "5902ff")),
            obd.requests,
        )
    }

    @Test
    fun clear_sendsTheClearRequest() = runBlocking {
        obd.answers[FrameId(0x7ec, "54ffffff")] = ObdResponse.Data("54")

        val result = repository.clear("EVC")

        assertEquals(DtcClearResult.Cleared(emptyList()), result)
        assertEquals(listOf("loadEcu EVC dtcs=false"), definitions.calls)
        assertEquals(listOf(FrameId(0x7ec, "54ffffff")), obd.requests)
    }

    @Test
    fun clear_failures() = runBlocking {
        obd.answers[FrameId(0x7ec, "54ffffff")] = ObdResponse.Data("7f1422")
        assertEquals(DtcFailure.UnexpectedAnswer("7f1422"), (repository.clear("EVC") as DtcClearResult.Failed).reason)

        obd.answers[FrameId(0x7ec, "54ffffff")] = ObdResponse.Error("-E-timeout")
        assertEquals(DtcFailure.RequestFailed("-E-timeout"), (repository.clear("EVC") as DtcClearResult.Failed).reason)

        // BCB has no clear field
        assertEquals(DtcFailure.NoClearField, (repository.clear("BCB") as DtcClearResult.Failed).reason)
        assertFalse(obd.requests.contains(FrameId(0x793, "54ffffff")))
    }

    @Test
    fun endDiagnostics_loadsTheCarAndRestartsThePoller() = runBlocking {
        repository.endDiagnostics()

        assertEquals(listOf("loadCar"), definitions.calls)
        assertEquals(1, applicationFieldsRegistered)
    }

    @Test
    fun read_reportsEveryStepInOrder() = runBlocking {
        definitions.fields -= "7ec.5902aa.16"
        obd.answers[FrameId(0x7ec, "5902ff")] = ObdResponse.Data("5902ff" + "c1178709" + "c11787zz")
        val steps = mutableListOf<DtcProgress>()

        repository.read("EVC") { steps += it }

        assertEquals(
            listOf(
                DtcProgress.Initialising,
                DtcProgress.Requesting("5902ff"),
                DtcProgress.Found(Dtc("c11787", "Pc11787", "description of c11787", 0x09, "flags 9")),
                DtcProgress.Problem(DtcProblem.Uninterpretable("c11787zz", "For input string: \"zz\" under radix 16")),
                DtcProgress.Requesting("5902aa"),
                DtcProgress.Problem(DtcProblem.NoRequestField("5902aa")),
            ),
            steps,
        )
    }

    @Test
    fun read_reportsTheSessionStart() = runBlocking {
        definitions.hasDefinitionFiles = false
        obd.answers[FrameId(0x793, "5003")] = ObdResponse.Error("-E-timeout")
        val steps = mutableListOf<DtcProgress>()

        repository.read("BCB") { steps += it }

        assertEquals(
            listOf(
                DtcProgress.Problem(DtcProblem.NoEcuDefinitions),
                DtcProgress.Initialising,
                DtcProgress.SessionStarting,
                DtcProgress.Problem(DtcProblem.SessionNotStarted("error result [-E-timeout]")),
            ),
            steps,
        )
    }

    @Test
    fun clear_initialisesTwiceAsDtcActivity() = runBlocking {
        obd.answers[FrameId(0x7ec, "54ffffff")] = ObdResponse.Data("54")
        val steps = mutableListOf<DtcProgress>()

        repository.clear("EVC") { steps += it }
        assertEquals(listOf(DtcProgress.Initialising, DtcProgress.Initialising), steps)

        steps.clear()
        repository.clear("BCB") { steps += it }
        assertEquals(listOf(DtcProgress.Initialising), steps)
    }
}
