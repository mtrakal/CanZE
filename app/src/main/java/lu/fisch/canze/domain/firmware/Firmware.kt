package lu.fisch.canze.domain.firmware

import lu.fisch.canze.domain.car.CarInfo

/** An ECU whose software versions can be read. */
data class FirmwareEcu(
    val mnemonic: String,
    val name: String,
    val fromId: Int,
    /** A diagnostic session has to be opened first ([startDiag] is its response id). */
    val sessionRequired: Boolean,
    val startDiag: String,
)

/** The four version lines of the firmware screen. */
enum class VersionSlot { DIAG_VERSION, SUPPLIER, SOFT, VERSION }

/**
 * The screens built on the firmware query: `FirmwareActivity` and the two test screens that write
 * the versions of another car's ECUs (`TwingoTestActivity`, `TwizyTestActivity`).
 */
enum class FirmwareKind(
    /** The CSV dump loads these definitions (`<folder>_Ecus.csv`, …) instead of the car's. */
    val assetFolder: String?,
    /** The screen lists the ECUs (tap one to read it) and the help text. */
    val listsEcus: Boolean,
    /** Closing the screen reloads the ECU list too (the dump replaced it). */
    val reloadsEcus: Boolean,
    /** Closing the screen after a dump shows "Done." again (`TwizyTestActivity` lacks the `isFinishing` check). */
    val doneOnClose: Boolean,
    /** The poller stays halted while the app is in the background (`setDoRestartQueueOnResume(false)`). */
    val keepsPollerHalted: Boolean,
) {
    FIRMWARE(null, listsEcus = true, reloadsEcus = false, doneOnClose = false, keepsPollerHalted = true),
    TWINGO("Twingo_3_Ph2/", listsEcus = false, reloadsEcus = true, doneOnClose = false, keepsPollerHalted = false),
    TWIZY("Twizy/", listsEcus = false, reloadsEcus = true, doneOnClose = true, keepsPollerHalted = false),
}

/** The ECU definitions the firmware screens work with (`Ecus`, `Frames`, `Fields`). */
interface FirmwareDefinitions {
    /** The ECUs the firmware screen lists: real, reachable ones (no R-LINK); airbag and ESC not in release builds. */
    fun listedEcus(): List<FirmwareEcu>

    /** All ECUs of the loaded definitions (the CSV dump). */
    fun allEcus(): List<FirmwareEcu>

    /** Loads the ECUs, frames and fields of another car ([FirmwareKind.assetFolder]). */
    fun loadAssets(folder: String)

    /** Loads the car's frames and fields (and with [withEcus] its ECUs) again. */
    fun loadCar(withEcus: Boolean)

    /** ZOE phase 2: the secure gateway may have to be opened. */
    val isPh2: Boolean

    /** Open the secure gateway of a phase 2 before the requests (`CarInfo.POKE_SECURE_GATEWAY`). */
    val pokeSecureGateway: Boolean
}

/** The CSV file the "write all to csv" button fills. */
interface FirmwareDump {
    /** Creates the file and tells the user its name; false if there is no storage or it cannot be created. */
    fun open(): Boolean

    /** Appends one line. */
    fun write(line: String)

    fun close()
}
