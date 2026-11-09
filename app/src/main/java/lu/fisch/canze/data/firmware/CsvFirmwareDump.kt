package lu.fisch.canze.data.firmware

import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.domain.firmware.FirmwareDump
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.settings.AppConstants

/**
 * [FirmwareDump] as `FirmwareActivity.createDump`: `Firmwares-<date>.csv` in the CanZE folder of
 * the external storage, "Wait, writing …" for the user.
 */
class CsvFirmwareDump(private val messages: UserMessages, private val logger: Logger = AppLog) : FirmwareDump {
    private var writer: BufferedWriter? = null

    override fun open(): Boolean {
        val file = folder()?.let { createFile(it) } ?: return false
        return try {
            // BufferedWriter for performance, true to set append to file flag
            writer = BufferedWriter(FileWriter(file, true))
            val format = MainActivity.getStringSingle(R.string.format_DumpWriting)
            messages.show(UserMessage.Text(String.format(Locale.getDefault(), format, file.path), MessageLevel.ALWAYS))
            true
        } catch (e: IOException) {
            logger.e("DiagDump: can't open file", e)
            false
        }
    }

    /** The CanZE folder on the external storage (created if needed); null without storage. */
    private fun folder(): String? {
        val path = when {
            !AppConstants.STORAGE_IS_AVAILABLE -> null.also { logger.d("FirmwareActivity.createDump: SDcard not available") }

            // ensure that there is a CanZE Folder in SDcard
            !CanZeApplication.container.isExternalStorageWritable() -> null.also { logger.d("FirmwareActivity.createDump: SDcard not writeable") }

            else -> CanZeApplication.container.externalFolder()
        } ?: return null
        val dir = File(path)
        val ready = dir.exists() || dir.mkdirs()
        logger.d((if (ready) "DiagDump: file_path:" else "DiagDump: Can't create directory:") + path)
        return path.takeIf { ready }
    }

    /** `Firmwares-<date>.csv` in [folder], created if it does not exist; null if that fails. */
    private fun createFile(folder: String): File? {
        val sdf = SimpleDateFormat(MainActivity.getStringSingle(R.string.format_YMDHMS), Locale.getDefault())
        val file = File(folder + "Firmwares-" + sdf.format(Calendar.getInstance().time) + ".csv")
        val exists = try {
            file.exists() || file.createNewFile().also { created ->
                logger.d((if (created) "DiagDump: NewFile:" else "DiagDump: Can't create file:") + file.path)
            }
        } catch (e: IOException) {
            logger.e("DiagDump: can't create file", e)
            false
        }
        return file.takeIf { exists }
    }

    override fun write(line: String) {
        try {
            writer?.append(line)
            writer?.append(System.lineSeparator())
        } catch (e: IOException) {
            logger.e("DiagDump: can't write", e)
        }
    }

    override fun close() {
        try {
            writer?.close()
        } catch (e: IOException) {
            logger.e("DiagDump: can't close", e)
        }
    }
}
