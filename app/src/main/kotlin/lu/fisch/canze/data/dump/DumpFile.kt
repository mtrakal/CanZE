package lu.fisch.canze.data.dump

import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import lu.fisch.canze.domain.dump.DumpWriter
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger

/**
 * [DumpWriter] as the old screens' `createDump`: `<folder><name>-<yyyy-MM-dd-HH-mm-ss>.txt` in the
 * external folder, if external storage is writable; the folder is created if needed.
 */
class DumpFile(
    private val writable: () -> Boolean,
    private val folder: () -> String,
    private val logger: Logger = AppLog,
    private val now: () -> Date = ::Date,
) : DumpWriter {
    private var writer: BufferedWriter? = null

    override fun open(name: String): String? {
        val path = writableFolder() ?: return null
        val fileName = path + name + "-" + SimpleDateFormat(FILE_DATE_FORMAT, Locale.getDefault()).format(now()) + ".txt"
        return fileName.takeIf { openWriter(File(it)) }
    }

    /** The export folder, created if needed; null when the storage is not writable or it cannot be created. */
    private fun writableFolder(): String? {
        if (!writable()) {
            logger.d("DumpFile: SDcard not writeable")
            return null
        }
        val path = folder()
        val dir = File(path)
        val exists = dir.exists() || dir.mkdirs()
        logger.d(if (exists) "DiagDump: file_path:$path" else "DiagDump: Can't create directory:$path")
        return path.takeIf { exists }
    }

    /** Creates the file if needed and opens it for appending. */
    private fun openWriter(file: File): Boolean = try {
        if (!file.exists() && !file.createNewFile()) {
            logger.d("DiagDump: Can't create file:" + file.path)
            false
        } else {
            writer = BufferedWriter(FileWriter(file, true))
            true
        }
    } catch (e: IOException) {
        logger.e("DiagDump: " + file.path, e)
        false
    }

    override fun write(text: String) {
        try {
            writer?.append(text)
            writer?.append(System.lineSeparator())
        } catch (e: IOException) {
            logger.e("DiagDump: write", e)
        }
    }

    override fun close() {
        try {
            writer?.close()
        } catch (e: IOException) {
            logger.e("DiagDump: close", e)
        }
        writer = null
    }

    private companion object {
        /** `@string/format_YMDHMS` (not translatable). */
        const val FILE_DATE_FORMAT = "yyyy-MM-dd-HH-mm-ss"
    }
}
