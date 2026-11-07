package lu.fisch.canze.data.firmware

import lu.fisch.canze.BuildConfig
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Ecu
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.domain.firmware.FirmwareDefinitions
import lu.fisch.canze.domain.firmware.FirmwareEcu

/**
 * [FirmwareDefinitions] over the app-wide singletons, as the firmware activities used them.
 * [definitionsReloaded] tells the polling flows that the fields are new objects.
 */
class AssetFirmwareDefinitions(private val definitionsReloaded: () -> Unit = {}) : FirmwareDefinitions {
    override fun listedEcus(): List<FirmwareEcu> = Ecus.instance.allEcus.filter { ecu ->
        // ensure we are only selecting true (as in physical boxes) and reachable (as in, i.e. skipping R-LINK) ECU's
        ecu.fromId > 0 && ecu.fromId != GATEWAY_ID && ecu.fromId != SECOND_GATEWAY_ID &&
            (BuildConfig.BRANCH != "master" || (!ecu.aliases.contains("AIRBAG") && !ecu.aliases.contains("ESC")))
    }.map { it.toFirmwareEcu() }

    override fun allEcus(): List<FirmwareEcu> = Ecus.instance.allEcus.map { it.toFirmwareEcu() }

    override fun loadAssets(folder: String) {
        Ecus.instance.load(folder + "_Ecus.csv")
        Frames.instance.load(folder + "_Frames.csv")
        Fields.instance.load(folder + "_Fields.csv")
        definitionsReloaded()
    }

    override fun loadCar(withEcus: Boolean) {
        if (withEcus) Ecus.instance.load()
        Frames.instance.load()
        Fields.instance.load()
        definitionsReloaded()
    }

    override val isPh2: Boolean
        get() = MainActivity.isPh2

    override val pokeSecureGateway: Boolean
        get() = MainActivity.pokeSecureGateway

    private fun Ecu.toFirmwareEcu() = FirmwareEcu(mnemonic, name, fromId, sessionRequired, startDiag)

    private companion object {
        /** The pseudo ECUs 0x800 / 0x801 of the definitions (gateway, R-LINK): not reachable. */
        const val GATEWAY_ID = 0x800
        const val SECOND_GATEWAY_ID = 0x801
    }
}
