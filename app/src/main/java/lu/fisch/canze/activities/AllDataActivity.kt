/*
    CanZE
    Take a closer look at your ZE car

    Copyright (C) 2015 - The CanZE Team
    http://canze.fisch.lu

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or any
    later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package lu.fisch.canze.activities

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.view.Surface
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Ecu
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.actors.Message
import lu.fisch.canze.actors.StoppableThread
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance

class AllDataActivity : CanzeActivity() {
    // queries all known fields for
    private var textView: TextView? = null
    private var bufferedDumpWriter: BufferedWriter? = null
    private var dumpInProgress = false
    private var resultbuffer: StringBuffer? = null
    private var bufferedLines = 0

    private var queryThread: StoppableThread? = null
    private var ticker: Long = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_alldata)

        textView = findViewById<TextView>(R.id.textResult)

        val arrayAdapter = ArrayAdapter<String?>(this, android.R.layout.simple_list_item_1)
        for (ecu in Ecus.instance.allEcus) {
            if (ecu.fromId > 0 && ecu.fromId != 0x800 && ecu.fromId != 0x801 &&
                (
                    BuildConfig.BRANCH != "master" || (
                        !ecu.aliases.contains("AIRBAG") &&
                            !ecu.aliases.contains("ESC")
                        )
                    )
            ) {
                arrayAdapter.add(ecu.mnemonic) // all reachable ECU's plus the Free Fields Computer. We skip the Virtual Fields Computer for now as it requires real fields and thus frames.
            }
        }

        // display the list
        val spinnerEcu = findViewById<Spinner>(R.id.ecuList)
        spinnerEcu.adapter = arrayAdapter

        val btnDiag = findViewById<Button>(R.id.allData)
        btnDiag.setOnClickListener(
            View.OnClickListener { v: View? ->
                val mne = spinnerEcu.selectedItem.toString()
                val ecu = Ecus.instance.getByMnemonic(mne)
                if (ecu != null) {
                    dogetAllData(ecu)
                } else {
                    appendResult("Can't find ECU:" + mne)
                }
            },
        )

        setDoRestartQueueOnResume(false)
        Thread(
            Runnable {
                displayProgressSpinner(true, R.id.progressBar_cyclic)
                // appendResult(R.string.message_PollerStopping);
                if (MainActivity.device != null) {
                    // stop the poller thread
                    MainActivity.device?.stopAndJoin()
                }

                if (MainActivity.device?.isConnected != true) {
                    appendResult(string.message_NoConnection)
                    // } else {
                    //    appendResult(MainActivity.getStringSingle(R.string.message_Ready));
                }
                displayProgressSpinner(false, R.id.progressBar_cyclic)
            },
        ).start()
    }

    override fun initListeners() {
    }

    private fun testerKeepalive() {
        ticker = Calendar.getInstance().timeInMillis
    }

    private fun testerKeepalive(ecu: Ecu) {
        if (!ecu.sessionRequired && !MainActivity.isPh2) return // quit ticker if no gateway and no session

        if (Calendar.getInstance().timeInMillis < ticker) return // then, quit if no timeout

        if (MainActivity.isPh2 && MainActivity.pokeSecureGateway) {
            // open the gateway
            MainActivity.device?.requestFrame(Frames.instance.getById(0x18daf1d2, "5003"))
        }
        // MainActivity.device.requestFrame(Frames.getInstance().getById(ecu.getFromId(), "7e01"));
        MainActivity.device?.requestFrame(Frames.instance.getById(ecu.fromId, ecu.startDiag))
        ticker = ticker + 3000
    }

    private fun testerInit(ecu: Ecu): Boolean {
        if (!ecu.sessionRequired) return true
        val filter = Integer.toHexString(ecu.fromId)
        // we are a testerInit
        appendResult(MainActivity.getStringSingle(string.message_StartTestSession) + " (testerInit)")
        // field = Fields.getInstance().getBySID(filter + ".7e01.0");
        val field = Fields.instance.getBySID(filter + "." + ecu.startDiag + ".0")
        if (field != null) {
            // query the Field
            val message: Message? = MainActivity.device?.requestFrame(field.frame)
            if (message != null && !message.isError) {
                val backRes = message.getData()
                // check the response
                if (backRes.lowercase(Locale.getDefault()).startsWith(ecu.startDiag)) {
                    testerKeepalive() // start the keepalive timer
                    return true
                } else {
                    appendResult("Start Diag Session, unexpected result [" + backRes + "]")
                }
            } else {
                appendResult("Start Diag Session, error result [" + (message?.getError() ?: "no device") + "]")
            }
        } else {
            appendResult(string.message_NoTestSessionField)
        }
        return false
    }

    private fun dogetAllData(ecu: Ecu) {
        // try to stop previous thread

        if (queryThread != null) {
            if (queryThread?.isAlive == true) {
                queryThread?.tryToStop()
                try {
                    queryThread?.join()
                } catch (e: Exception) {
                    MainActivity.debug(e.message)
                }
            }
        }

        queryThread = StoppableThread(
            Runnable {
                // Stop responding to rotation
                freezeOrientation()
                // clear the screen
                clearResult()
                displayProgressSpinner(true, R.id.progressBar_cyclic)
                appendResult("Query " + ecu.name + " (renault ID:" + ecu.renaultId + ")")

                // here initialize this particular ECU diagnostics fields
                try {
                    Frames.instance.load(ecu)
                    Fields.instance.load(MainActivity.assetPrefix + ecu.mnemonic + "_Fields.csv")
                } catch (e: Exception) {
                    appendResult(string.message_NoEcuDefinition)
                    // Reload the default frame & timings
                    Frames.instance.load()
                    Fields.instance.load()
                    // Don't care about DTC's and tests
                    return@Runnable
                }

                // re-initialize the device
                appendResult(string.message_SendingInit)

                // re-initialize the device
                if (MainActivity.device?.initDevice(1) != true) {
                    appendResult(string.message_InitFailed)
                    displayProgressSpinner(false, R.id.progressBar_cyclic)
                    return@Runnable
                }

                createDump(ecu)
                testerInit(ecu)

                // for (Frame frame : Frames.getInstance().getAllFrames()) {    <<< this is not thread-safe!
                for (i in Frames.instance.allFrames.indices) {
                    // see if we need to stop right now
                    if ((Thread.currentThread() as StoppableThread).isStopped) return@Runnable

                    val frame = Frames.instance.get(i) ?: continue
                    if (frame.responseId.let { it != null && !it.startsWith("5") }) { // ship dtc commands and mode controls

                        testerKeepalive(ecu) // may need to set a keepalive/session

                        if (frame.containingFrame != null || ecu.fromId == 0x801) { // only use subframes and free frames

                            // query the Frame

                            val message: Message? = MainActivity.device?.requestFrame(frame)
                            if (message != null && !message.isError) { // isError is also true when a 7f is returned
                                // process the frame by going through all the contained fields
                                // setting their values and notifying all listeners (there should be none)
                                message.onMessageCompleteEvent()
                                // output all the contained fields
                                for (field in frame.allFields) {
                                    appendResultBuffered(field.debugValue)
                                }
                            } else {
                                // for readability output all contained fields, but instead of the field value state the frame error
                                for (field in frame.allFields) {
                                    appendResultBuffered(field.getDebugValue(message?.getError() ?: "no device"))
                                }
                                if (message?.isError7f != true) { // it makes no sense to re-initialize the device if a 7f is returned
                                    if (MainActivity.device?.initDevice(1) != true) {
                                        appendResultBuffered(MainActivity.getStringSingle(string.message_InitFailed))
                                        break
                                    }
                                }
                            }
                        }
                    }
                }
                appendResultBuffered("") // empty buffer
                closeDump()
                if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), string.message_DumpDone)
                displayProgressSpinner(false, R.id.progressBar_cyclic)
                // allow rotation again
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            },
        )
        queryThread?.start()
    }

    // Ensure all UI updates are done on the UiThread
    private fun clearResult() {
        runOnUiThread(Runnable { textView?.text = "" })
    }

    private fun appendResultBuffered(str: String) {
        // optimize speed and avoid ANRs by reducing UI work
        if (dumpInProgress) log(str)
        if (bufferedLines-- == 0 || str.isEmpty()) {
            if (resultbuffer != null) { // empty buffer
                appendResult(resultbuffer.toString())
            }
            resultbuffer = StringBuffer()
            bufferedLines = 100
        }
        resultbuffer?.append(str)?.append("\n")
    }

    private fun appendResult(str: String?) {
        if (dumpInProgress) log(str)
        val localStr = str
        runOnUiThread(Runnable { textView?.append(localStr) })
    }

    private fun appendResult(strResource: Int) {
        val localStr: String = MainActivity.getStringSingle(strResource)
        appendResult(localStr)
    }

    private fun log(text: String?) {
        if (!dumpInProgress) return
        try {
            bufferedDumpWriter?.append(text)
            bufferedDumpWriter?.append(System.getProperty("line.separator"))
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    private fun createDump(ecu: Ecu) {
        dumpInProgress = false

        if (!MainActivity.storageIsAvailable) {
            MainActivity.debug("AllDataActivity.createDump: SDcard not available")
            return
        }

        // ensure that there is a CanZE Folder in SDcard
        if (!MainActivity.getInstance().isExternalStorageWritable) {
            MainActivity.debug("AllDataActivity.createDump: SDcard not writeable")
            return
        }

        val file_path: String = MainActivity.getInstance().externalFolder
        val dir = File(file_path)
        if (!dir.exists()) {
            if (!dir.mkdirs()) {
                MainActivity.debug("DiagDump: Can't create directory:" + file_path)
                return
            }
        }
        MainActivity.debug("DiagDump: file_path:" + file_path)

        val sdf = SimpleDateFormat(MainActivity.getStringSingle(string.format_YMDHMS), Locale.getDefault())
        val exportdataFileName = file_path + ecu.mnemonic + "-" + sdf.format(Calendar.getInstance().getTime()) + ".txt"

        val logFile = File(exportdataFileName)
        if (!logFile.exists()) {
            try {
                if (!logFile.createNewFile()) {
                    MainActivity.debug("DiagDump: Can't create file:" + exportdataFileName)
                    return
                }
                MainActivity.debug("DiagDump: NewFile:" + exportdataFileName)
            } catch (e: IOException) {
                e.printStackTrace()
                return
            }
        }

        try {
            // BufferedWriter for performance, true to set append to file flag
            bufferedDumpWriter = BufferedWriter(FileWriter(logFile, true))
            dumpInProgress = true
            if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), MainActivity.getStringSingle(string.format_DumpWriting), exportdataFileName)
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    private fun closeDump() {
        try {
            if (dumpInProgress) {
                bufferedDumpWriter?.close()
                if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Done.")
            }
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    private fun displayProgressSpinner(on: Boolean, id: Int) {
        // remove progress spinners
        runOnUiThread(
            Runnable {
                val pb = findViewById<ProgressBar?>(id)
                if (pb != null) pb.visibility = if (on) View.VISIBLE else View.GONE
            },
        )
    }

    @SuppressLint("SourceLockedOrientationActivity") // this is done to avoid restarting the long running activity
    private fun freezeOrientation() {
        val rotation = windowManager.defaultDisplay.rotation
        when (resources.configuration.orientation) {
            Configuration.ORIENTATION_PORTRAIT -> if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_180) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
            } else {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }

            Configuration.ORIENTATION_LANDSCAPE -> if (rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_90) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            }
        }
    }

    override fun onDestroy() {
        // stop the query thread if still running

        if (queryThread?.isAlive == true) {
            queryThread?.tryToStop()
            try {
                queryThread?.join()
            } catch (e: Exception) {
                MainActivity.debug(e.message)
            }
        }

        closeDump()

        // Reload the frame & timings
        Frames.instance.load()
        Fields.instance.load()

        // restart the poller
        if (MainActivity.device != null) {
            MainActivity.device?.initConnection()
            // register application wide fields
            MainActivity.getInstance().registerApplicationFields()
        }

        super.onDestroy()
    }
}
