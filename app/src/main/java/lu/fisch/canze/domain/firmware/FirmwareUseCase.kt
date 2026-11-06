package lu.fisch.canze.domain.firmware

import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.obd.FrameDefinitions
import lu.fisch.canze.domain.obd.FrameField
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse
import lu.fisch.canze.domain.obd.PollerControl

/**
 * The software versions of the ECUs, as `FirmwareActivity` (and the Twingo / Twizy test screens)
 * read them with the poller stopped: [readOne] for the ECU tapped in the list, [dumpAll] for every
 * ECU into a CSV file. The screen calls [start] when it opens and [finish] when it closes.
 *
 * The requests, their order, the debug line texts and the version texts are the activity's.
 */
class FirmwareUseCase(
    private val obd: ObdRepository,
    private val frames: FrameDefinitions,
    private val definitions: FirmwareDefinitions,
    private val poller: PollerControl,
    private val dump: FirmwareDump,
    private val messages: UserMessages,
    /** The debug line of the screen (`MainActivity.dropDebugMessage`). */
    private val debugMessage: (String) -> Unit,
    private val logger: Logger = AppLog,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /**
     * A CSV file has been opened. As in the activity it stays true after the dump has finished,
     * and while it is true tapping an ECU does nothing.
     */
    @Volatile
    var dumpInProgress: Boolean = false
        private set

    /** When the secure gateway has to be poked next (phase 2). */
    private var ticker = 0L

    fun listedEcus(): List<FirmwareEcu> = definitions.listedEcus()

    /** The screen opened: stop the poller (the gateway of a ZE50 is not triggered then). */
    suspend fun start() = poller.stop()

    /** Reads the versions of [ecu]; each line goes to [show] as soon as it is known. */
    suspend fun readOne(ecu: FirmwareEcu, show: (VersionSlot, String) -> Unit) {
        if (definitions.isPh2 && definitions.pokeSecureGateway) {
            // open the gateway, as the poller is stopped
            queryFrame(getFrame(GATEWAY))
        }
        if (ecu.sessionRequired) {
            // open the ecu, as the poller is stopped
            queryFrame(getFrame(FrameId(ecu.fromId, ecu.startDiag)))
        }
        processOneEcu(ecu, show)
    }

    /**
     * Writes the versions of all ECUs to a CSV file. [onStarted] runs first (the screen shows its
     * progress). Returns false when the dongle could not be initialised: as in the activity the
     * progress then stays on.
     */
    suspend fun dumpAll(kind: FirmwareKind, onStarted: () -> Unit): Boolean {
        onStarted()
        // re-initialize the device
        if (!poller.initDevice()) return false

        kind.assetFolder?.let { definitions.loadAssets(it) }

        dumpInProgress = false
        dumpInProgress = dump.open()
        ticker = now()
        log("ECU, Version Type, Version data")

        if (definitions.isPh2 && definitions.pokeSecureGateway) {
            // open the gateway, as the poller is stopped
            queryFrame(getFrame(GATEWAY))
        }

        for (ecu in definitions.allEcus()) {
            // see if we need to stop right now
            coroutineContext.ensureActive()
            if (ecu.fromId > 0 && (ecu.fromId < FIRST_GATEWAY_ID || ecu.fromId >= FIRST_ID_AFTER_GATEWAYS)) {
                keepAlive()
                if (ecu.sessionRequired) {
                    // open the ecu, as the poller is stopped
                    queryFrame(getFrame(FrameId(ecu.fromId, ecu.startDiag)))
                }
                processOneEcu(ecu) { _, text -> log(text) }
            }
        }
        closeDump(toast = true)
        return true
    }

    /** The screen closed: close the dump, load the car's definitions again and restart the poller. */
    suspend fun finish(kind: FirmwareKind) {
        closeDump(toast = kind.doneOnClose)
        // reload the frames & timings
        definitions.loadCar(withEcus = kind.reloadsEcus)
        poller.restart()
    }

    private suspend fun processOneEcu(ecu: FirmwareEcu, show: (VersionSlot, String) -> Unit) {
        // query the frame
        val identification = getFrame(FrameId(ecu.fromId, "6180"))
        if (identification != null) {
            val fields = queryFrame(identification)
            if (fields != null) {
                for (field in fields) {
                    val (slot, label) = IDENTIFICATION_FIELDS[field.from] ?: continue
                    show(slot, versionText(field, ecu.mnemonic + label))
                }
            }
            return
        }

        // else 2nd approach: one request per value
        for ((responseId, slot, label) in SECOND_APPROACH) {
            val field = getFrame(FrameId(ecu.fromId, responseId))?.let { queryFrame(it) }?.firstOrNull()
            if (field != null) show(slot, versionText(field, ecu.mnemonic + label))
        }
    }

    /** The frame if the car defines it (its name goes to the debug line), else null. */
    private fun getFrame(frame: FrameId): FrameId? {
        val defined = frames.find(frame)
        if (defined == null) {
            debugMessage(String.format(Locale.getDefault(), "Frame for this ECU %X.%s not found", frame.canId, frame.responseId))
            return null
        }
        debugMessage(defined.name)
        return frame
    }

    /** Requests the frame and decodes the answer into its fields; null (and the error on the debug line) if it failed. */
    private suspend fun queryFrame(frame: FrameId?): List<FrameField>? {
        if (frame == null) return null
        return when (val answer = obd.request(frame, pausePoller = false, updateFields = true)) {
            is ObdResponse.Error -> {
                debugMessage(answer.reason)
                null
            }

            is ObdResponse.Data -> {
                logger.d("msg:" + answer.hex)
                frames.find(frame)?.fields
            }
        }
    }

    private suspend fun keepAlive() {
        if (!definitions.isPh2) return // quit ticker if no gateway and no session
        if (now() < ticker) return // then, quit if no timeout
        if (definitions.isPh2 && definitions.pokeSecureGateway) {
            // open the gateway
            obd.request(GATEWAY, pausePoller = false)
        }
        ticker += KEEPALIVE_MS
    }

    private fun log(text: String) {
        if (!dumpInProgress) return
        dump.write(text)
    }

    private fun closeDump(toast: Boolean) {
        if (!dumpInProgress) return
        dump.close()
        if (toast) messages.show(UserMessage.Text("Done.", MessageLevel.ALWAYS))
    }

    companion object {
        /** The secure gateway of a phase 2 ("open" request). */
        val GATEWAY = FrameId(0x18daf1d2, "5003")
        const val KEEPALIVE_MS = 3000L

        /** CAN ids 0x800 … 0x8ff are no ECUs (gateways, R-LINK); the dump skips them. */
        private const val FIRST_GATEWAY_ID = 0x800
        private const val FIRST_ID_AFTER_GATEWAYS = 0x900

        /** Numbers of up to 8 bits show as 2 hex digits. */
        private const val BYTE_BITS = 8

        /** The values in the identification frame ("6180"): start bit to line and label. */
        private val IDENTIFICATION_FIELDS = mapOf(
            56 to (VersionSlot.DIAG_VERSION to ", diagVersion"),
            64 to (VersionSlot.SUPPLIER to ", supplier"),
            128 to (VersionSlot.SOFT to ", soft"),
            144 to (VersionSlot.VERSION to ", version"),
        )

        private val SECOND_APPROACH = listOf(
            Triple("62f1a0", VersionSlot.DIAG_VERSION, ", diagVersion"),
            Triple("62f18a", VersionSlot.SUPPLIER, ", supplier"),
            Triple("62f194", VersionSlot.SOFT, ", soft:"),
            Triple("62f195", VersionSlot.VERSION, ", version:"),
        )

        /** As `setSoftwareValue`: text fields as they are, numbers as 2 (up to 8 bits) or 4 hex digits. */
        fun versionText(field: FrameField, label: String): String = when {
            field.isString -> label + ":" + field.text
            field.to - field.from < BYTE_BITS -> label + String.format(Locale.getDefault(), ":%02X", field.value.toInt())
            else -> label + String.format(Locale.getDefault(), ":%04X", field.value.toInt())
        }
    }
}
