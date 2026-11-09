package lu.fisch.canze.data.research

import java.io.File
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.research.ResearchDefinitions
import lu.fisch.canze.domain.research.ResearchField
import lu.fisch.canze.domain.research.ResearchLoad
import lu.fisch.canze.domain.settings.AppConstants

/**
 * [ResearchDefinitions] as `ResearchActivity` loaded them: `_Research.csv` in the CanZE folder into
 * the `Fields` singleton. [definitionsReloaded] tells the polling flows that the fields are new objects.
 */
class FileResearchDefinitions(private val definitionsReloaded: () -> Unit = {}, private val logger: Logger = AppLog) : ResearchDefinitions {
    override fun load(): ResearchLoad {
        val fileName by lazy { CanZeApplication.container.externalFolder() + RESEARCH_FILE }
        val problem = when {
            !AppConstants.STORAGE_IS_AVAILABLE -> "SDcard not available"
            !CanZeApplication.container.isExternalStorageWritable() -> "SDcard not writeable"
            !File(fileName).exists() -> "$fileName does not exist"
            else -> null
        }
        return if (problem != null) ResearchLoad.Failed("Research.onCreate: $problem") else loadFields(fileName)
    }

    private fun loadFields(fileName: String): ResearchLoad {
        // reloading the frames is essential as it removes earlier linked fields so those fields
        // are no longer updated, leading to all sort of extra log entries
        Frames.instance.load()
        val loaded = try {
            Fields.instance.load(fileName)
            true
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception, // as ResearchActivity: any problem of the user's file
        ) {
            logger.e("Research: could not load $fileName", e)
            Fields.instance.load()
            false
        }
        definitionsReloaded()
        if (!loaded) return ResearchLoad.Failed("Research.onCreate: could not load $fileName")
        return ResearchLoad.Loaded(
            Fields.instance.allFields.map { ResearchField(it.sID, "${it.name} (${it.getUnit()})", it.decimals, it.isString) },
        )
    }

    override fun restore() {
        // reload default data
        Frames.instance.load()
        Fields.instance.load()
        definitionsReloaded()
    }

    override var fieldLogMode: Boolean
        get() = MainActivity.fieldLogMode
        set(value) {
            MainActivity.fieldLogMode = value
        }

    private companion object {
        const val RESEARCH_FILE = "_Research.csv"
    }
}
