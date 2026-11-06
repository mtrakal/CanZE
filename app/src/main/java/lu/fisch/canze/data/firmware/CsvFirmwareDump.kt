package lu.fisch.canze.data.firmware

import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.domain.firmware.FirmwareDump
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages

/**
 * [FirmwareDump] as `FirmwareActivity.createDump`: `Firmwares-<date>.csv` in the CanZE folder of
 * the external storage, "Wait, writing …" for the user.
 */
class CsvFirmwareDump(
    private val messages: UserMessages,
    private val logger: Logger = AppLog,
) : FirmwareDump {
    private var writer: BufferedWriter? = null

    override fun open(): Boolean {
        if (!MainActivity.storageIsAvailable) {
            logger.d("FirmwareActivity.createDump: SDcard not available")
            return false
        }
        // ensure that there is a CanZE Folder in SDcard
        if (!MainActivity.getInstance().isExternalStorageWritable) {
            logger.d("FirmwareActivity.createDump: SDcard not writeable")
            return false
        }

        val filePath: String = MainActivity.getInstance().externalFolder
        val dir = File(filePath)
        if (!dir.exists() && !dir.mkdirs()) {
            logger.d("DiagDump: Can't create directory:$filePath")
            return false
        }
        logger.d("DiagDump: file_path:$filePath")

        val sdf = SimpleDateFormat(MainActivity.getStringSingle(R.string.format_YMDHMS), Locale.getDefault())
        val fileName = filePath + "Firmwares-" + sdf.format(Calendar.getInstance().time) + ".csv"

        val logFile = File(fileName)
        if (!logFile.exists()) {
            try {
                if (!logFile.createNewFile()) {
                    logger.d("DiagDump: Can't create file:$fileName")
                    return false
                }
                logger.d("DiagDump: NewFile:$fileName")
            } catch (e: IOException) {
                logger.e("DiagDump: can't create file", e)
                return false
            }
        }

        return try {
            // BufferedWriter for performance, true to set append to file flag
            writer = BufferedWriter(FileWriter(logFile, true))
            val format = MainActivity.getStringSingle(R.string.format_DumpWriting)
            messages.show(UserMessage.Text(String.format(Locale.getDefault(), format, fileName), MessageLevel.ALWAYS))
            true
        } catch (e: IOException) {
            logger.e("DiagDump: can't open file", e)
            false
        }
    }

    override fun write(line: String) {
        try {
            writer?.append(line)
            writer?.append(System.getProperty("line.separator"))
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
