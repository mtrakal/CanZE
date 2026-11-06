package lu.fisch.canze.classes

import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.adapters.LoggerField
import lu.fisch.canze.interfaces.FieldListener

/**
 * Created by robert.fisch on 07.03.17.
 */
class LoggingLogger private constructor() : FieldListener {
    /* ****************************
         * fields to register
         * ****************************/
    val loggingFields: ArrayList<LoggerField> = ArrayList()

    init {
        load()
    }

    /**
     * 
     * @param field     field to add to the logger
     * @param interval  in secondes!!
     */
    fun add(field: Field, interval: Int) {
        val loggerField = LoggerField(field, interval)
        if (!loggingFields.contains(loggerField)) {
            MainActivity.device?.addApplicationField(field, interval * 1000)
            loggingFields.add(loggerField)
            save()
        }
    }

    fun getField(index: Int): Field {
        return loggingFields.get(index).field
    }

    fun getIntnerval(index: Int): Int {
        return loggingFields.get(index).interval
    }

    fun size(): Int {
        return loggingFields.size
    }

    fun remove(index: Int) {
        loggingFields.removeAt(index)
        save()
    }

    fun remove(field: Field?) {
        loggingFields.removeAll { it?.field == field }
        save()
    }

    fun clear() {
        loggingFields.clear()
        save()
    }

    /* ****************************
     * save / load a set of SIDs
     * ****************************/
    fun save() {
        val settings = MainActivity.getInstance().getSharedPreferences(MainActivity.PREFERENCES_FILE, 0)
        val editor = settings.edit()
        editor.putStringSet("loggingFields", this.fields)
        editor.putStringSet("loggingIntervals", this.intervals)
        editor.apply()
    }

    fun load() {
        val settings = MainActivity.getInstance().getSharedPreferences(MainActivity.PREFERENCES_FILE, 0)
        val loggingFields: MutableSet<String?> = settings.getStringSet("loggingFields", java.util.HashSet<String?>()) ?: java.util.HashSet<String?>()
        val loggingIntervals: MutableSet<String?> = settings.getStringSet("loggingIntervals", java.util.HashSet<String?>()) ?: java.util.HashSet<String?>()
        setFieldsIntervals(loggingFields, loggingIntervals)
    }

    val fields: HashSet<String?>
        get() {
            val result = java.util.HashSet<String?>()
            for (i in 0..<size()) {
                result.add(loggingFields.get(i).field.sID)
                MainActivity.debug("LoggerSize Save Field " + i + " = " + loggingFields.get(i).field.sID)
            }
            return result
        }

    val intervals: HashSet<String?>
        get() {
            val result = java.util.HashSet<String?>()
            for (i in 0..<size()) {
                result.add(loggingFields.get(i).interval.toString() + "")
                MainActivity.debug("LoggerSize Save Interval " + i + " = " + loggingFields.get(i).interval)
            }
            return result
        }

    fun setFieldsIntervals(fields: MutableSet<String?>, intervalls: MutableSet<String?>) {
        clear()

        MainActivity.debug("LoggerSize Load = " + fields.size)

        val fieldArray = fields.toTypedArray<String?>()
        val intervalArray = intervalls.toTypedArray<String?>()

        if (fieldArray.size == intervalArray.size) {
            for (i in fieldArray.indices) {
                val field = Fields.instance.getBySID(fieldArray[i]) ?: continue // SID no longer known
                add(field, intervalArray[i]!!.toInt())
            }
        } else MainActivity.debug("LoggingLogger: list of SID's (" + fieldArray.size + ") has different size than list of intervals (" + intervalArray.size + ").")
    }

    /* ****************************
     * loggingLogger stuff
     * ****************************/
    override fun onFieldUpdateEvent(field: Field) {
    }

    companion object {
        /* ****************************
     * Singleton stuff
     * ****************************/
        private var loggingLogger: LoggingLogger? = null

        @JvmStatic
        val instance: LoggingLogger
            get() {
                if (loggingLogger == null) loggingLogger = LoggingLogger()
                return loggingLogger!!
            }
    }
}
