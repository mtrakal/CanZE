package lu.fisch.canze.domain.alldata

import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse

/** What "All data" does, step by step (the screen turns each step into its text). */
sealed interface AllDataStep {
    /** A query of [ecu] starts. */
    data class Started(val ecu: QueryEcu) : AllDataStep

    /** The ECU has no definitions: the query ends here. */
    data object NoDefinitions : AllDataStep

    /** Initialising the dongle. */
    data object Initialising : AllDataStep

    /** The dongle could not be initialised: the query ends here. */
    data object InitFailed : AllDataStep

    /** The dongle is ready, the frames are read next (the dump file is opened now). */
    data class Ready(val ecu: QueryEcu) : AllDataStep

    data object SessionStarting : AllDataStep

    data object NoSessionField : AllDataStep

    /** The session did not start: "error result […]" / "unexpected result […]". */
    data class SessionNotStarted(val detail: String) : AllDataStep

    /** The fields of one frame, one line each. */
    data class Fields(val lines: List<String>) : AllDataStep

    /** A request failed and the dongle could not be initialised again: the frames end here. */
    data object ReinitFailed : AllDataStep

    data object Finished : AllDataStep
}

/**
 * Reads every frame of one ECU, as `AllDataActivity`: the ECU's definitions replace the car's, the
 * dongle and the diagnostic session are initialised, then each diagnostic subframe (or each free
 * frame of the free fields ECU) is requested and decoded into its fields. The session is kept
 * alive every 3 s; after a failed request (not a negative answer) the dongle is initialised again.
 *
 * The poller must be stopped ([AllDataSource.stopPoller]) while this runs. One instance per screen:
 * the keepalive time carries over from one query to the next, as before.
 */
class QueryAllDataUseCase(private val source: AllDataSource, private val obd: ObdRepository, private val now: () -> Long = System::currentTimeMillis) {
    /** When the diagnostic session has to be refreshed next. */
    private var keepaliveDue = 0L

    fun ecus(): List<QueryEcu> = source.ecus()

    fun findEcu(mnemonic: String): QueryEcu? = source.findEcu(mnemonic)

    /** When the screen opens: false if no dongle is connected. */
    suspend fun stopPoller(): Boolean = source.stopPoller()

    /** When the screen goes: the car's definitions and the poller again. */
    suspend fun restart() = source.restart()

    suspend operator fun invoke(ecu: QueryEcu, report: (AllDataStep) -> Unit) {
        report(AllDataStep.Started(ecu))
        if (!source.loadEcu(ecu)) {
            report(AllDataStep.NoDefinitions)
            return
        }
        report(AllDataStep.Initialising)
        if (!source.initDevice()) {
            report(AllDataStep.InitFailed)
            return
        }
        report(AllDataStep.Ready(ecu))
        startSession(ecu, report)
        readFrames(ecu, report)
        report(AllDataStep.Finished)
    }

    private suspend fun readFrames(ecu: QueryEcu, report: (AllDataStep) -> Unit) {
        for (frame in source.frames()) {
            coroutineContext.ensureActive()
            if (prepare(ecu, frame) && !readFrame(frame, report)) {
                report(AllDataStep.ReinitFailed)
                break
            }
        }
    }

    /**
     * Skips DTC requests and mode controls; for the other diagnostic frames the session is kept
     * alive first. True for the frames to read: subframes, and the free frames of the free fields ECU.
     */
    private suspend fun prepare(ecu: QueryEcu, frame: EcuFrame): Boolean {
        val responseId = frame.id.responseId
        if (responseId == null || responseId.startsWith(SERVICE_RESPONSE_PREFIX)) return false
        keepSessionAlive(ecu)
        return frame.isSubframe || ecu.fromId == FREE_FIELDS_ECU
    }

    /** Requests one frame and reports its fields; false if the dongle had to be, and could not be, initialised again. */
    private suspend fun readFrame(frame: EcuFrame, report: (AllDataStep) -> Unit): Boolean =
        when (val answer = obd.request(frame.id, pausePoller = false, updateFields = true)) {
            is ObdResponse.Data -> {
                report(AllDataStep.Fields(frame.fieldLines()))
                true
            }

            is ObdResponse.Error -> {
                // for readability all fields, with the frame error instead of a value
                report(AllDataStep.Fields(frame.fieldLines(answer.reason)))
                // initialising again makes no sense after a negative answer of the ECU
                answer.reason == NEGATIVE_RESPONSE || source.initDevice()
            }
        }

    private suspend fun startSession(ecu: QueryEcu, report: (AllDataStep) -> Unit) {
        if (!ecu.sessionRequired) return
        report(AllDataStep.SessionStarting)
        if (!source.hasField(Integer.toHexString(ecu.fromId) + "." + ecu.startDiag + ".0")) {
            report(AllDataStep.NoSessionField)
            return
        }
        when (val answer = obd.request(FrameId(ecu.fromId, ecu.startDiag), pausePoller = false)) {
            is ObdResponse.Error -> report(AllDataStep.SessionNotStarted("error result [" + answer.reason + "]"))

            is ObdResponse.Data ->
                if (answer.hex.lowercase(Locale.getDefault()).startsWith(ecu.startDiag)) {
                    keepaliveDue = now()
                } else {
                    report(AllDataStep.SessionNotStarted("unexpected result [" + answer.hex + "]"))
                }
        }
    }

    /** Refreshes the diagnostic session every 3 s (ECUs that need one, all ECUs of a phase 2). */
    private suspend fun keepSessionAlive(ecu: QueryEcu) {
        if (!ecu.sessionRequired && !source.isPh2) return
        if (now() < keepaliveDue) return
        // (opening the secure gateway first is switched off, see CarInfo.POKE_SECURE_GATEWAY)
        val session = FrameId(ecu.fromId, ecu.startDiag)
        if (source.hasFrame(session)) obd.request(session, pausePoller = false)
        keepaliveDue += KEEPALIVE_MS
    }

    companion object {
        /** The ECU of the free frames. */
        const val FREE_FIELDS_ECU = 0x801

        /** Response ids of DTC requests and mode controls start with 5. */
        const val SERVICE_RESPONSE_PREFIX = "5"

        /** The error of an ISO-TP answer starting with 7f (`Message`): a negative response of the ECU. */
        const val NEGATIVE_RESPONSE = "-E-Message.isotp.startswith7f"

        const val KEEPALIVE_MS = 3000L
    }
}
