package lu.fisch.canze.classes

import android.os.Handler
import android.os.Looper
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.actors.Field
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.interfaces.FieldListener

/**
 * Created by Chris Mattheis on 03/11/15.
 * don't use yet - still work in progress
 */
class DataLogger : FieldListener {
    private var dcVolt = 0.0 // holds the DC voltage, so we can calculate the power when the amps come in
    private var realSpeed = 0.0
    private var dcPwr = 0.0

    private var var_SoC: String? = null
    private var var_Pedal: String? = null
    private var var_MeanEffectiveTorque: String? = null
    private var var_Odometer: String? = null
    private var var_realSpeed: String? = null
    private var var_Consumption: String? = null
    private var var_dcVolt: String? = null
    private var var_dcPwr: String? = null
    private var var_rangeInBat: String? = null

    private var subscribedFields: ArrayList<Field>? = null

    // -------- Data Definitions copied from Driving Activity -- end ---
    private var logFile: File? = null
    private var activated = false

    private val z: Long = 2

    private val sdf = SimpleDateFormat(AppStrings.getStringSingle(R.string.format_YMDHMS), Locale.getDefault())

    // milliSeconds == 0 --> get current time
    // milliSeconds > 0 --> use the time given as parameter
    private fun getDateString(milliSeconds: Long, dateFormat: String?): String {
        // Create a DateFormatter object for displaying date in specified format.
        val formatter = SimpleDateFormat(dateFormat, Locale.getDefault())
        // Create a calendar object that will convert the date and time value in milliseconds to date.
        val calendar = Calendar.getInstance()
        if (milliSeconds > 0) {
            calendar.timeInMillis = milliSeconds
        }
        return formatter.format(calendar.getTime())
    }

    val isCreated: Boolean
        get() = (logFile != null)

    fun activate(state: Boolean): Boolean {
        var result = state
        AppLog.d("DataLogger: activate > request = " + state)

        if (activated != state) {
            if (state) { // now need to activate, open file, start timer
                result = start()
                activated = result // only true in case of no errors
                // debug("DataLogger: start");
            } else { // now need to de-activate, close file, stop timer
                result = stop()
                activated = false // always false
                // debug("DataLogger: stop ");
            }
        }
        AppLog.d("DataLogger: activate > return " + result)
        return result
    }

    fun createNewLog(): Boolean {
        var result = false

        // ensure that there is a CanZE Folder in SDcard
        if (!CanZeApplication.container.isExternalStorageWritable()) {
            AppLog.w("DataLogger: SDcard not writeable")
            return false
        }
        val file_path = CanZeApplication.container.externalFolder()
        val dir = File(file_path)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        AppLog.d("DataLogger: file_path:" + file_path)

        // SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss");
        val exportdataFileName = file_path + "data-" + sdf.format(Calendar.getInstance().getTime()) + ".log"

        logFile = File(exportdataFileName)
        if (!logFile!!.exists()) {
            try {
                if (!logFile!!.createNewFile()) {
                    AppLog.w("Datalogger:createNewLog: can't create file:" + exportdataFileName)
                    logFile = null
                    return false
                }
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }

        try {
            // BufferedWriter for performance, true to set append to file flag
            val fileWriter = FileWriter(logFile, true)
            val bufferedWriter = BufferedWriter(fileWriter)
            // set global static BufferedWriter dataexportStream later
            // if (true) {
            //    bufferedWriter.append("this is just a test if stream is writeable");
            //    bufferedWriter.newLine();
            //    bufferedWriter.close();
            // }
            bufferedWriter.close()
            result = true
        } catch (e: IOException) {
            e.printStackTrace()
        }
        return result
    }

    // private long intervall = 5000;
    private val intervall = 5000

    private val handler = Handler(Looper.getMainLooper())

    private val runnable: Runnable = object : Runnable {
        override fun run() {
            // write data to file
            // Long tsLong = System.currentTimeMillis(); // Method 1
            var tsLong = Date().time // Method 2

            val DateString = getDateString(0, AppStrings.getStringSingle(R.string.format_YMDHMS))
            // String DateString = getDateString( 0 , "yyyy-MM-dd-HH-mm-ss");
            tsLong = tsLong shr 8
            val timestamp = tsLong.toString()

            // String dataWithNewLine= sdf.format(Calendar.getInstance()) + data + System.getProperty("line.separator");

            // if(!isCreated()) createNewLog();

            // try {
            //    BufferedWriter bufferedWriter = new BufferedWriter(new FileWriter(logFile, true));
            //    bufferedWriter.append(data);
            //    bufferedWriter.close();
            // }
            // catch (IOException e) {
            //    e.printStackTrace();
            // }
            if (realSpeed + dcPwr > 0) { // only log while driving or charging
                val dataWithNewLine = (
                    timestamp +
                        ";" + DateString +
                        ";" + String.format(Locale.getDefault(), "%.3f", realSpeed) + ";" + String.format(Locale.getDefault(), "%.3f", dcPwr) + ";" + var_SoC +
                        ";" + var_dcVolt +
                        ";" + var_dcPwr +
                        ";" + var_Pedal +
                        ";" + var_MeanEffectiveTorque +
                        ";" + var_Odometer +
                        ";" + var_realSpeed +
                        ";" + var_Consumption +
                        ";" + var_rangeInBat
                    )
                log(dataWithNewLine)
            }
            handler.postDelayed(this, intervall.toLong())
        }
    }

    // SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.getDefault());
    // Checks if external storage is available for read and write
    init {
        AppLog.d("DataLogger: constructor called")
    }

    /**
     * Appends a line of text to the log file
     *
     * @param text the text line. A CR will be added automatically
     */
    fun log(text: String?) {
        // the made-up values of the demo mode are not logged
        if (CanZeApplication.container.appState.demoMode) return
        if (!this.isCreated) createNewLog()
        if (logFile == null) return
        AppLog.d("DataLogger - log: " + text)

        try {
            val bufferedWriter = BufferedWriter(FileWriter(logFile, true))
            bufferedWriter.append(text + System.getProperty("line.separator"))
            bufferedWriter.close()
        } catch (e: IOException) {
            // e.printStackTrace();
        }
    }

    fun start(): Boolean {
        // open logfile
        // start timer
        AppLog.d("DataLogger: start")
        handler.postDelayed(runnable, 400)
        initListeners()
        return createNewLog()
    }

    fun stop(): Boolean {
        // flush and close logfile
        // stop timer
        AppLog.d("DataLogger: stop")
        logFile = null
        handler.removeCallbacks(runnable)

        // free up the listeners again
        if (subscribedFields != null) {
            for (field in subscribedFields) {
                field.removeListener(this)
            }
            subscribedFields?.clear()
        }
        AppLog.d("DataLogger: stop - and logFile = null")
        return true
    }

    fun destroy() {
        handler.removeCallbacks(runnable)
        stop()
    }

    private fun addListener(sid: String, intervalMs: Int) {
        val field: Field?
        field = CanZeApplication.container.fields.getBySID(sid)
        if (field != null) {
            field.addListener(this)
            // CanZeApplication.container.device.addActivityField(field, intervalMs);
            CanZeApplication.container.device?.addApplicationField(field, intervalMs)
            subscribedFields?.add(field)
        } else {
            AppToast.toast(MessageLevel.ALWAYS, AppStrings.getStringSingle(R.string.format_NoSid), "Datalogger", sid)
        }
    }

    private fun initListeners() {
        subscribedFields = ArrayList<Field>()

        AppLog.d("DataLogger: initListeners")

        // Make sure to add ISO-TP listeners grouped by ID
        addListener(SID_Consumption, intervall) // 2000
        addListener(SID_Pedal, intervall) // 2000
        addListener(SID_MeanEffectiveTorque, intervall) // 2000
        addListener(SID_DriverBrakeWheel_Torque_Request, intervall) // 2000
        addListener(SID_ElecBrakeWheelsTorqueApplied, intervall) // 2000
        addListener(SID_RealSpeed, intervall) // 2000
        addListener(SID_SoC, intervall) // 3600
        addListener(SID_RangeEstimate, intervall) // 3600

        // addListener(SID_EVC_SoC);
        addListener(SID_EVC_Odometer, intervall) // 6000
        addListener(SID_EVC_TractionBatteryVoltage, intervall) // 5000
        addListener(SID_EVC_TractionBatteryCurrent, intervall) // 2000
    }

    // This is the event fired as soon as this the registered fields are
    // getting updated by the corresponding reader class.
    override fun onFieldUpdateEvent(field: Field) {
        val fieldId = field.sID
        when (fieldId) {
            SID_SoC -> var_SoC = field.printValue

            SID_Pedal -> var_Pedal = field.printValue

            SID_MeanEffectiveTorque -> var_MeanEffectiveTorque = field.printValue

            SID_EVC_Odometer -> var_Odometer = "" + (field.getValue().toInt())

            SID_RealSpeed -> {
                realSpeed = (Math.round(field.getValue() * 10.0) / 10.0)
                var_realSpeed = "" + realSpeed
            }

            SID_EVC_TractionBatteryVoltage -> {
                // save DC voltage for DC power purposes
                dcVolt = field.getValue()
                var_dcVolt = field.printValue
            }

            SID_EVC_TractionBatteryCurrent -> {
                // calculate DC power
                dcPwr = Math.round(dcVolt * field.getValue() / 100.0) / 10.0
                var_dcPwr = field.printValue
            }

            SID_Consumption -> {
                dcPwr = field.getValue()
                if (realSpeed > 5) {
                    var_Consumption = "" + (Math.round(1000.0 * dcPwr / realSpeed) / 10.0)
                } else {
                    var_Consumption = "-"
                }
            }

            SID_RangeEstimate -> var_rangeInBat = "" + field.getValue().toInt()

            SID_DriverBrakeWheel_Torque_Request -> {}

            SID_ElecBrakeWheelsTorqueApplied -> {}
        }
    }

    companion object {
        /* ****************************
         * Singleton stuff
         * ****************************/
        private var dataLogger: DataLogger? = null

        val instance: DataLogger
            get() {
                if (dataLogger == null) dataLogger = DataLogger()
                return dataLogger!!
            }

        /* ****************************
         * Datalogger stuff
         * ****************************/
        // -------- Data Definitions copied from Driving Activity -- start ---
        // for ISO-TP optimization to work, group all identical CAN ID's together when calling addListener
        // free data
        private const val SID_Consumption = "800.6109.24" // EVC
        private const val SID_Pedal = "186.40" // EVC
        private const val SID_MeanEffectiveTorque = "800.610b.24"
        private const val SID_RealSpeed = "5d7.0" // ESC-ABS
        private const val SID_SoC = "42e.0" // EVC
        private const val SID_RangeEstimate = "654.42" // EVC
        private const val SID_DriverBrakeWheel_Torque_Request = "130.44" // UBP braking wheel torque the driver wants
        private const val SID_ElecBrakeWheelsTorqueApplied = "1f8.28" // UBP 10ms

        // ISO-TP data
        //  private static final String SID_EVC_SoC                              = "7ec.622002.24"; //  (EVC)
        //  private static final String SID_EVC_RealSpeed                        = "7ec.622003.24"; //  (EVC)
        private const val SID_EVC_Odometer = "7ec.622006.24" //  (EVC)

        //  private static final String SID_EVC_Pedal                            = "7ec.62202e.24"; //  (EVC)
        private const val SID_EVC_TractionBatteryVoltage = "7ec.623203.24" //  (EVC)
        private const val SID_EVC_TractionBatteryCurrent = "7ec.623204.24" //  (EVC)
        private const val SID_MaxCharge = "7bb.6101.336"
    }
}
