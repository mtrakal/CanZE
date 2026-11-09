package lu.fisch.canze.classes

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
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.settings.AppConstants

/**
 * Created by Chris Mattheis on 03/11/15.
 * don't use yet - still work in progress
 */
class FieldLogger private constructor() {
    /* ****************************
     * Datalogger stuff
     * ****************************/
    private var sdf = SimpleDateFormat(MainActivity.getStringSingle(R.string.format_YMDHMS), Locale.US)
    private var firstLog = true
    private var logFile: File? = null

    private val isCreated: Boolean
        get() = (logFile != null)

    private fun createNewLog(): Boolean {
        if (!AppConstants.STORAGE_IS_AVAILABLE) {
            AppLog.w("AllDataActivity.createDump: SDcard not available")
            return false
        }
        if (!CanZeApplication.container.isExternalStorageWritable()) {
            AppLog.w("DiagDump: SDcard not writeable")
            return false
        }
        val file_path = CanZeApplication.container.externalFolder()

        val dir = File(file_path)
        if (!dir.exists()) {
            dir.mkdirs()
        }

        val exportdataFileName = file_path + "field-" + sdf.format(Calendar.getInstance().getTime()) + ".log"

        logFile = File(exportdataFileName)
        if (!logFile!!.exists()) {
            try {
                if (!logFile!!.createNewFile()) {
                    AppLog.w("FieldLogger.CreateNewLog: can't create file:" + exportdataFileName)
                    logFile = null
                    return false
                }
            } catch (e: IOException) {
                e.printStackTrace()
                logFile = null
                return false
            }
        }

        try {
            // BufferedWriter for performance, true to set append to file flag
            val fileWriter = FileWriter(logFile, true)
            val bufferedWriter = BufferedWriter(FileWriter(logFile, true))

            // header
            bufferedWriter.append("Datetime,SID,Name,Value,Unit\n")
            bufferedWriter.close()

            sdf = SimpleDateFormat(MainActivity.getStringSingle(R.string.format_YMDHMSs), Locale.US)

            return true
        } catch (e: IOException) {
            e.printStackTrace()
        }
        logFile = null
        return false
    }

    /**
     * Appends a line of text to the log file
     *
     * @param text the text line. A CR will be added automatically
     */
    fun log(text: String?) {
        if (logFile == null && firstLog) createNewLog()
        firstLog = false

        if (logFile != null) {
            try {
                val bufferedWriter = BufferedWriter(FileWriter(logFile, true))
                bufferedWriter.append(sdf.format(Calendar.getInstance().getTime()) + "," + text + "\n")
                bufferedWriter.close()
            } catch (e: IOException) {
                e.printStackTrace()
                logFile = null
            }
        }
    }

    companion object {
        /* ****************************
         * Singleton stuff
         * ****************************/
        @JvmField
        val instance: FieldLogger = FieldLogger()
    }
}
