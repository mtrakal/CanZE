package lu.fisch.canze.data.dtc

import lu.fisch.canze.BuildConfig
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Dtcs
import lu.fisch.canze.actors.Ecu
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.domain.dtc.Dtc
import lu.fisch.canze.domain.obd.FrameId

/** The definition files (`Ecus`, `Frames`, `Fields`, `Dtcs`) the DTC queries work with. */
interface EcuDefinitions {
    /** The ECUs a diagnostics screen lists. */
    fun diagnosableEcus(): List<Ecu>

    fun findEcu(mnemonic: String): Ecu?

    /** Loads the frames, fields and (with [withDtcs]) DTC texts of [ecu]; false if it has none. */
    fun loadEcu(ecu: Ecu, withDtcs: Boolean): Boolean

    /** Loads the car's frames and fields again. */
    fun loadCar()

    fun hasField(sid: String): Boolean

    fun hasFrame(frame: FrameId): Boolean

    /** The texts for a DTC of the loaded ECU. */
    fun describe(code: String, flags: Int): Dtc

    /** ZOE phase 2: ECUs behind the gateway need the diagnostic session kept alive. */
    val isPh2: Boolean
}

/** [EcuDefinitions] over the app-wide singletons, as `DtcActivity` used them. */
object AssetEcuDefinitions : EcuDefinitions {
    override fun diagnosableEcus(): List<Ecu> = Ecus.instance.allEcus.filter { ecu ->
        // only real, known, reachable ECUs; airbag and ESC not in release builds
        ecu.fromId > 0 && ecu.fromId != VIRTUAL_ECU && ecu.fromId != FREE_FRAMES_ECU &&
            (BuildConfig.BRANCH != "master" || (!ecu.aliases.contains("AIRBAG") && !ecu.aliases.contains("ESC")))
    }

    override fun findEcu(mnemonic: String): Ecu? = Ecus.instance.getByMnemonic(mnemonic)

    // as DtcActivity: whatever fails while loading the ECU's files, the car's definitions are used
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun loadEcu(ecu: Ecu, withDtcs: Boolean): Boolean = try {
        Frames.instance.load(ecu)
        Fields.instance.load(MainActivity.assetPrefix + ecu.mnemonic + "_Fields.csv")
        if (withDtcs) {
            Dtcs.instance.load(
                MainActivity.assetPrefix + ecu.mnemonic + "_Dtcs.csv",
                MainActivity.assetPrefix + ecu.mnemonic + "_Tests.csv",
            )
        }
        true
    } catch (e: Exception) {
        // fall back to the default frames and fields; DTC texts and tests do not matter then
        loadCar()
        false
    }

    override fun loadCar() {
        Frames.instance.load()
        Fields.instance.load()
    }

    override fun hasField(sid: String): Boolean = Fields.instance.getBySID(sid) != null

    override fun hasFrame(frame: FrameId): Boolean {
        val responseId = frame.responseId
        return if (responseId == null) {
            Frames.instance.getById(frame.canId) != null
        } else {
            Frames.instance.getById(frame.canId, responseId) != null
        }
    }

    override fun describe(code: String, flags: Int): Dtc = Dtc(
        code = code,
        displayCode = Dtcs.instance.getDisplayCodeById(code),
        description = Dtcs.instance.getDescriptionById(code),
        flags = flags,
        flagDescription = Dtcs.instance.getFlagDescription(flags),
    )

    override val isPh2: Boolean
        get() = MainActivity.isPh2

    /** The virtual ECU (computed fields) and the one of the free frames: no diagnostics. */
    private const val VIRTUAL_ECU = 0x800
    private const val FREE_FRAMES_ECU = 0x801
}
