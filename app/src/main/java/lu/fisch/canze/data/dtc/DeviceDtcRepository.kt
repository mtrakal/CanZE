package lu.fisch.canze.data.dtc

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import lu.fisch.canze.actors.Ecu
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.dtc.DiagnosticEcu
import lu.fisch.canze.domain.dtc.Dtc
import lu.fisch.canze.domain.dtc.DtcClearResult
import lu.fisch.canze.domain.dtc.DtcFailure
import lu.fisch.canze.domain.dtc.DtcProblem
import lu.fisch.canze.domain.dtc.DtcProgress
import lu.fisch.canze.domain.dtc.DtcReadResult
import lu.fisch.canze.domain.dtc.DtcRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse
import java.util.Locale
import kotlin.coroutines.coroutineContext

/**
 * [DtcRepository] with the logic of `DtcActivity`: the requests go through [obd] with the poller
 * stopped, the dongle and the diagnostic session are (re)initialised before each query and the
 * session is kept alive every 3 s.
 */
class DeviceDtcRepository(
    private val device: () -> Device?,
    private val obd: ObdRepository,
    private val definitions: EcuDefinitions = AssetEcuDefinitions,
    private val registerApplicationFields: () -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : DtcRepository {

    /** When the diagnostic session has to be refreshed next. */
    private var keepaliveDue = 0L

    override fun ecus(): List<DiagnosticEcu> =
        definitions.diagnosableEcus().map { DiagnosticEcu(it.mnemonic, it.name, it.renaultId) }

    override suspend fun startDiagnostics(): Boolean = withContext(io) {
        val current = device()
        current?.stopAndJoin()
        current?.isConnected == true
    }

    override suspend fun read(ecuMnemonic: String, progress: (DtcProgress) -> Unit): DtcReadResult = withContext(io) {
        val problems = Problems(progress)
        val ecu = definitions.findEcu(ecuMnemonic) ?: return@withContext DtcReadResult.Failed(DtcFailure.UnknownEcu, problems.toList())
        if (!definitions.loadEcu(ecu, withDtcs = true)) problems += DtcProblem.NoEcuDefinitions
        progress(DtcProgress.Initialising)

        val current = device() ?: return@withContext DtcReadResult.Failed(DtcFailure.NoConnection, problems.toList())
        if (!current.initDevice(1) || !startSession(ecu, problems, progress)) {
            return@withContext DtcReadResult.Failed(DtcFailure.InitFailed, problems.toList())
        }

        val dtcs = mutableListOf<Dtc>()
        val filter = Integer.toHexString(ecu.fromId)
        for (request in ecu.getDtcs.split(";")) {
            keepSessionAlive(ecu)
            progress(DtcProgress.Requesting(request))
            if (!definitions.hasField("$filter.$request.16")) {
                problems += DtcProblem.NoRequestField(request)
                continue
            }
            when (val answer = obd.request(FrameId(ecu.fromId, request), pausePoller = false)) {
                is ObdResponse.Error -> problems += DtcProblem.UnexpectedAnswer(request, answer.reason)
                is ObdResponse.Data ->
                    if (!answer.hex.startsWith(DtcResponse.POSITIVE_READ)) {
                        problems += DtcProblem.UnexpectedAnswer(request, answer.hex)
                    } else {
                        for (block in DtcResponse.blocks(answer.hex)) {
                            coroutineContext.ensureActive()
                            val flags = block.flags
                            if (flags == null) {
                                problems += DtcProblem.Uninterpretable(block.raw, block.error ?: "")
                            } else if (!DtcResponse.isNeverTested(flags)) {
                                try {
                                    val dtc = definitions.describe(block.code, flags)
                                    dtcs += dtc
                                    progress(DtcProgress.Found(dtc))
                                } catch (e: Exception) {
                                    problems += DtcProblem.Uninterpretable(block.raw, e.message ?: e.toString())
                                }
                            }
                        }
                    }
            }
        }
        DtcReadResult.Read(dtcs, problems.toList())
    }

    override suspend fun clear(ecuMnemonic: String, progress: (DtcProgress) -> Unit): DtcClearResult = withContext(io) {
        val problems = Problems(progress)
        val ecu = definitions.findEcu(ecuMnemonic) ?: return@withContext DtcClearResult.Failed(DtcFailure.UnknownEcu, problems.toList())
        if (!definitions.loadEcu(ecu, withDtcs = false)) problems += DtcProblem.NoEcuDefinitions
        progress(DtcProgress.Initialising)

        val filter = Integer.toHexString(ecu.fromId)
        if (!definitions.hasField("$filter.$CLEAR_ALL.0")) {
            return@withContext DtcClearResult.Failed(DtcFailure.NoClearField, problems.toList())
        }
        // as DtcActivity: "sending init" a second time
        progress(DtcProgress.Initialising)
        if (device()?.initDevice(1) != true) return@withContext DtcClearResult.Failed(DtcFailure.InitFailed, problems.toList())

        // as DtcActivity: clear even if the session did not start
        startSession(ecu, problems, progress)
        keepaliveDue = now()

        when (val answer = obd.request(FrameId(ecu.fromId, CLEAR_ALL), pausePoller = false)) {
            is ObdResponse.Error -> DtcClearResult.Failed(DtcFailure.RequestFailed(answer.reason), problems.toList())
            is ObdResponse.Data ->
                if (answer.hex.startsWith(DtcResponse.POSITIVE_CLEAR)) DtcClearResult.Cleared(problems.toList())
                else DtcClearResult.Failed(DtcFailure.UnexpectedAnswer(answer.hex), problems.toList())
        }
    }

    override suspend fun endDiagnostics() = withContext(io) {
        definitions.loadCar()
        val current = device()
        if (current != null) {
            current.initConnection()
            registerApplicationFields()
        }
    }

    /** Opens the diagnostic session if the ECU needs one; true when it is open (or not needed). */
    private suspend fun startSession(ecu: Ecu, problems: MutableList<DtcProblem>, progress: (DtcProgress) -> Unit): Boolean {
        if (!ecu.sessionRequired) return true
        progress(DtcProgress.SessionStarting)
        val filter = Integer.toHexString(ecu.fromId)
        if (!definitions.hasField(filter + "." + ecu.startDiag + ".0")) {
            problems += DtcProblem.NoSessionField
            return false
        }
        when (val answer = obd.request(FrameId(ecu.fromId, ecu.startDiag), pausePoller = false)) {
            is ObdResponse.Error -> problems += DtcProblem.SessionNotStarted("error result [" + answer.reason + "]")
            is ObdResponse.Data ->
                if (answer.hex.lowercase(Locale.getDefault()).startsWith(ecu.startDiag)) {
                    keepaliveDue = now()
                    return true
                } else {
                    problems += DtcProblem.SessionNotStarted("unexpected result [" + answer.hex + "]")
                }
        }
        return false
    }

    /** Refreshes the diagnostic session every 3 s (ECUs that need one, all ECUs of a phase 2). */
    private suspend fun keepSessionAlive(ecu: Ecu) {
        if (!ecu.sessionRequired && !definitions.isPh2) return
        if (now() < keepaliveDue) return
        // (opening the secure gateway first is switched off, see MainActivity.pokeSecureGateway)
        val session = FrameId(ecu.fromId, ecu.startDiag)
        if (definitions.hasFrame(session)) obd.request(session, pausePoller = false)
        keepaliveDue += KEEPALIVE_MS
    }

    /** The problems so far; each one is also reported as progress when it is added. */
    private class Problems(private val progress: (DtcProgress) -> Unit) : ArrayList<DtcProblem>() {
        override fun add(element: DtcProblem): Boolean {
            progress(DtcProgress.Problem(element))
            return super.add(element)
        }
    }

    private companion object {
        /** Response id of "clear all DTCs". */
        const val CLEAR_ALL = "54ffffff"
        const val KEEPALIVE_MS = 3000L
    }
}
