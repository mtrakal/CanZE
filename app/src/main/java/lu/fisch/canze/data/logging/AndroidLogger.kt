package lu.fisch.canze.data.logging

import android.util.Log
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.classes.DebugLogger
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.settings.AppConstants

/**
 * Logger implementation with the behaviour of the former `MainActivity` debug function: logcat with the
 * CanZE tag and, while the debug log is switched on in the settings, the debug log file
 * (`DebugLogger`). The level only selects the logcat priority; the file gets the plain message
 * as before, followed by the exception if there is one.
 */
class AndroidLogger(
    private val tag: String = AppConstants.TAG,
    private val fileLogEnabled: () -> Boolean = { AppConstants.STORAGE_IS_AVAILABLE && CanZeApplication.container.appState.debugLogMode },
    private val fileLog: (String) -> Unit = { DebugLogger.instance.log(it) },
) : Logger {

    override fun v(message: String?, throwable: Throwable?) = log(Log.VERBOSE, message, throwable)

    override fun d(message: String?, throwable: Throwable?) = log(Log.DEBUG, message, throwable)

    override fun i(message: String?, throwable: Throwable?) = log(Log.INFO, message, throwable)

    override fun w(message: String?, throwable: Throwable?) = log(Log.WARN, message, throwable)

    override fun e(message: String?, throwable: Throwable?) = log(Log.ERROR, message, throwable)

    private fun log(priority: Int, message: String?, throwable: Throwable?) {
        val text = message ?: "null"
        when (priority) {
            Log.VERBOSE -> Log.v(tag, text, throwable)
            Log.INFO -> Log.i(tag, text, throwable)
            Log.WARN -> Log.w(tag, text, throwable)
            Log.ERROR -> Log.e(tag, text, throwable)
            else -> if (throwable == null) Log.d(tag, text) else Log.d(tag, text, throwable)
        }
        if (fileLogEnabled()) {
            fileLog(if (throwable == null) text else text + " " + Log.getStackTraceString(throwable))
        }
    }
}
