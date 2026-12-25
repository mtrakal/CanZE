package lu.fisch.canze.data.elmtest

import java.io.File
import java.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import lu.fisch.canze.domain.elmtest.DongleReport
import lu.fisch.canze.domain.elmtest.DongleReports
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger

/**
 * [DongleReports] as JSON in [file] (the app's own files), at most [MAX_REPORTS] of them: the oldest go first.
 * An unreadable file counts as empty and is logged.
 */
class FileDongleReports(private val file: File, private val logger: Logger = AppLog) : DongleReports {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()
    private var reports: List<DongleReport>? = null

    override fun list(): List<DongleReport> = synchronized(lock) { load() }

    override fun add(report: DongleReport) = synchronized(lock) { save((listOf(report) + load()).take(MAX_REPORTS)) }

    override fun removeUpTo(timeMs: Long) = synchronized(lock) { save(load().filter { it.timeMs > timeMs }) }

    private fun load(): List<DongleReport> = reports ?: read().also { reports = it }

    private fun read(): List<DongleReport> = try {
        // older reports kept the address in the dongle name: never send it
        if (file.exists()) json.decodeFromString<List<DongleReport>>(file.readText()).map { it.copy(info = it.info.withoutAddress()) } else emptyList()
    } catch (e: IOException) {
        logger.d("Dongle reports: can't read $file: $e")
        emptyList()
    } catch (e: SerializationException) {
        logger.d("Dongle reports: can't read $file: $e")
        emptyList()
    }

    private fun save(list: List<DongleReport>) {
        reports = list
        try {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(list))
        } catch (e: IOException) {
            logger.d("Dongle reports: can't write $file: $e")
        }
    }

    private companion object {
        const val MAX_REPORTS = 50
    }
}
