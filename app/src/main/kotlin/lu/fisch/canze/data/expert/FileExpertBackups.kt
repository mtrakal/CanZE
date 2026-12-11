package lu.fisch.canze.data.expert

import java.io.File
import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import lu.fisch.canze.domain.expert.ExpertBackup
import lu.fisch.canze.domain.expert.ExpertBackups
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.obd.EcuAddress

/**
 * [ExpertBackups] as JSON in [file] (in the app's own files: it survives updates, not an uninstall).
 * Every change is written at once; an unreadable file counts as empty and is logged.
 */
class FileExpertBackups(private val file: File, private val logger: Logger = AppLog) : ExpertBackups {

    @Serializable
    private data class Entry(
        val id: String,
        val timeMs: Long,
        val function: String,
        val ecuName: String,
        val toId: Int,
        val fromId: Int,
        val startDiag: String,
        val did: String,
        val before: String,
        val after: String,
        val restored: Boolean = false,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private var entries: List<Entry>? = null

    override fun list(): List<ExpertBackup> = synchronized(lock) { load().map { it.toBackup() } }

    override fun add(backup: ExpertBackup) = synchronized(lock) { save(listOf(backup.toEntry()) + load()) }

    override fun markRestored(id: String) = synchronized(lock) { save(load().map { if (it.id == id) it.copy(restored = true) else it }) }

    private fun load(): List<Entry> = entries ?: read().also { entries = it }

    private fun read(): List<Entry> = try {
        if (file.exists()) json.decodeFromString<List<Entry>>(file.readText()) else emptyList()
    } catch (e: IOException) {
        logger.d("Expert backups: can't read $file: $e")
        emptyList()
    } catch (e: SerializationException) {
        logger.d("Expert backups: can't read $file: $e")
        emptyList()
    }

    private fun save(list: List<Entry>) {
        entries = list
        try {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(list))
        } catch (e: IOException) {
            logger.d("Expert backups: can't write $file: $e")
        }
    }

    private fun Entry.toBackup() = ExpertBackup(id, timeMs, function, EcuAddress(ecuName, toId, fromId, startDiag), did, before, after, restored)

    private fun ExpertBackup.toEntry() = Entry(id, timeMs, function, ecu.name, ecu.toId, ecu.fromId, ecu.startDiag, did, before, after, restored)
}
