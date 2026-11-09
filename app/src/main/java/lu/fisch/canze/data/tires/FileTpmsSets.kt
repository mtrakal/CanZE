package lu.fisch.canze.data.tires

import java.io.File
import java.io.IOException
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.settings.AppConstants
import lu.fisch.canze.domain.tires.TpmsSetResult
import lu.fisch.canze.domain.tires.TpmsSets
import lu.fisch.canze.domain.tires.Wheel

/** [TpmsSets] as `TiresActivity.load` / `save`: one line "FL,FR,RR,RL" in `_Tires<set>.csv` of the CanZE folder. */
class FileTpmsSets(private val logger: Logger = AppLog) : TpmsSets {
    override fun load(set: String): TpmsSetResult {
        val fileName = fileName(set)
        ensureFolder()
        return try {
            val line = File(fileName).bufferedReader().use { it.readLine() }
            val ids = line?.split(",")?.dropLastWhile { it.isEmpty() }.orEmpty()
            // the activity failed on a short line (and on an empty file)
            if (ids.size < Wheel.entries.size) TpmsSetResult.WrongFormat(fileName) else TpmsSetResult.Loaded(ids.take(Wheel.entries.size))
        } catch (e: IOException) {
            logger.d("Tires: can't read $fileName: $e")
            TpmsSetResult.CantAccess(fileName)
        }
    }

    override fun save(set: String, ids: List<String>): TpmsSetResult {
        val fileName = fileName(set)
        ensureFolder()
        return try {
            File(fileName).writeText(ids.joinToString(",") + "\n")
            TpmsSetResult.Saved
        } catch (e: IOException) {
            logger.d("Tires: can't write $fileName: $e")
            TpmsSetResult.CantAccess(fileName)
        }
    }

    private fun fileName(set: String) = CanZeApplication.container.externalFolder() + "_Tires" + set + ".csv"

    /** `ensureFolderThere`: its result was not used. */
    private fun ensureFolder() {
        when {
            !AppConstants.STORAGE_IS_AVAILABLE -> logger.d("AllDataActivity.createDump: SDcard not available")
            !CanZeApplication.container.isExternalStorageWritable() -> logger.d("DiagDump: SDcard not writeable")
            else -> File(CanZeApplication.container.externalFolder()).mkdirs()
        }
    }
}
