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
import android.text.Html
import android.text.method.LinkMovementMethod
import android.util.TypedValue
import android.view.Surface
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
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
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.actors.Message
import lu.fisch.canze.actors.StoppableThread
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

// Jeroen
class FirmwareActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    // displays firmware version of an eCU, or
    // writes firmware version of all ECUs to a CSv
    private var queryThread: StoppableThread? = null
    private var bufferedDumpWriter: BufferedWriter? = null
    private var dumpInProgress = false
    private var ticker: Long = 0

    @SuppressLint("StringFormatMatches")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_firmware)

        var index = 0
        for (ecu in Ecus.instance.allEcus) {
            // ensure we are only selecting true (as in physical boxes) and reachable (as in, i.e. skipping R-LINK) ECU's
            if (ecu.fromId > 0 && ecu.fromId != 0x800 && ecu.fromId != 0x801 &&
                (
                    BuildConfig.BRANCH != "master" || (
                        !ecu.aliases.contains("AIRBAG") &&
                            !ecu.aliases.contains("ESC")
                        )
                    )
            ) {
                val tv: TextView?
                tv = findViewById<TextView?>(resources.getIdentifier("lEcu" + index, "id", packageName))
                if (tv != null) {
                    val thisEcu = ecu
                    tv.text = ecu.mnemonic + " (" + ecu.name + ")"
                    tv.setOnClickListener(
                        View.OnClickListener { v: View? ->
                            if (dumpInProgress) return@OnClickListener
                            showSelected(v!!) // clear out previous values an the selection bar, and set the new bar
                            doGetOneFirmware(thisEcu) // get the new values and populate
                        },
                    )
                    index++
                } else {
                    MainActivity.toast(MainActivity.TOAST_NONE.toInt(), MainActivity.getStringSingle(string.format_NoView), "lEcu", index.toString())
                }
            }
        }

        val btnCsvSave = findViewById<Button>(R.id.csvFirmware)
        btnCsvSave.setOnClickListener(View.OnClickListener { v: View? -> doGetAllFirmware() })
        val textView = findViewById<TextView>(R.id.link)
        textView.text = Html.fromHtml(MainActivity.getStringSingle(string.help_Ecus))
        textView.movementMethod = LinkMovementMethod.getInstance()

        setDoRestartQueueOnResume(false)
        Thread(
            Runnable {
                if (MainActivity.device != null) {
                    // stop the poller thread
                    // note tht for the ZE50, the gateway is now not triggered
                    MainActivity.device?.stopAndJoin()
                }
            },
        ).start()
    }

    private fun showSelected(v: View) {
        var tv: View?
        var bgColor = -0xc0c0d
        val a = TypedValue()
        theme.resolveAttribute(android.R.attr.windowBackground, a, true)
        if (a.type >= TypedValue.TYPE_FIRST_COLOR_INT && a.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            bgColor = a.data
        }

        // deselect bg color ecu list
        var index = 0
        while ((findViewById<View?>(resources.getIdentifier("lEcu" + index, "id", packageName)).also { tv = it }) != null) {
            tv?.setBackgroundColor(bgColor)
            index++
        }
        /*
        for (Ecu ecu : Ecus.getInstance().getAllEcus()) {
            if (ecu.getFromId() > 0 && ecu.getFromId() < 0x800) {
                tv = findViewById(getResources().getIdentifier("lEcu" + Integer.toHexString(ecu.getFromId()).toLowerCase(), "id", getPackageName()));
                if (tv != null) {
                    tv.setBackgroundColor(bgColor);
                }
            }
        }
         */
        // set bg selected ecu
        v.setBackgroundColor(-0x7f7f80) // selected color

        // clear out old values
        setSoftwareValue(R.id.textDiagVersion, null, "")
        setSoftwareValue(R.id.textSupplier, null, "")
        setSoftwareValue(R.id.textSoft, null, "")
        setSoftwareValue(R.id.textVersion, null, "")
    }

    private fun doGetOneFirmware(ecu: Ecu) {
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

        // clear out the result fields from previous results
        setSoftwareValue(R.id.textDiagVersion, null, null)
        setSoftwareValue(R.id.textSupplier, null, null)
        setSoftwareValue(R.id.textSoft, null, null)
        setSoftwareValue(R.id.textVersion, null, null)

        queryThread = StoppableThread(
            Runnable {
                if (MainActivity.isPh2 && MainActivity.pokeSecureGateway) {
                    // open the gateway, as the poller is stopped
                    queryFrame(getFrame(0x18daf1d2, "5003"))
                }
                if (ecu.sessionRequired) {
                    // open the ecu, as the poller is stopped
                    queryFrame(getFrame(ecu.fromId, ecu.startDiag))
                }
                // get the info
                processOneEcu(ecu, R.id.textDiagVersion, R.id.textSupplier, R.id.textSoft, R.id.textVersion)
            },
        )
        queryThread?.start()
    }

    private fun doGetAllFirmware() {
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
                freezeOrientation()
                var frame: Frame?

                displayProgress(true, R.id.progressBar_cyclic3, R.id.csvFirmware)
                // re-initialize the device
                if (MainActivity.device?.initDevice(1) != true) {
                    return@Runnable
                }
                createDump()
                ticker = Calendar.getInstance().timeInMillis
                log("ECU, Version Type, Version data")

                if (MainActivity.isPh2 && MainActivity.pokeSecureGateway) {
                    frame = getFrame(0x18daf1d2, "5003") // open the gateway, as the poller is stopped
                    queryFrame(frame)
                }

                for (ecu in Ecus.instance.allEcus) {
                    // see if we need to stop right now
                    if ((Thread.currentThread() as StoppableThread).isStopped) return@Runnable
                    if (ecu.fromId > 0 && (ecu.fromId < 0x800 || ecu.fromId >= 0x900)) {
                        keepAlive()
                        if (ecu.sessionRequired) {
                            frame = getFrame(ecu.fromId, ecu.startDiag) // open the ecu, as the poller is stopped
                            queryFrame(frame)
                        }
                        processOneEcu(ecu, 0, 0, 0, 0)
                    }
                }
                closeDump()
                displayProgress(false, R.id.progressBar_cyclic3, R.id.csvFirmware)
            },
        )
        queryThread?.start()
    }

    private fun processOneEcu(ecu: Ecu, idDiag: Int, idSupplier: Int, idSoft: Int, idVersion: Int) {
        // query the Frame
        var frame = getFrame(ecu.fromId, "6180")
        if (frame != null) {
            frame = queryFrame(frame)
            if (frame != null) {
                for (field in frame.allFields) {
                    when (field.getFrom()) {
                        56 -> setSoftwareValue(idDiag, field, ecu.mnemonic + ", diagVersion")
                        64 -> setSoftwareValue(idSupplier, field, ecu.mnemonic + ", supplier")
                        128 -> setSoftwareValue(idSoft, field, ecu.mnemonic + ", soft")
                        144 -> setSoftwareValue(idVersion, field, ecu.mnemonic + ", version")
                    }
                }
            }
            return
        }

        // else 2nd approach
        frame = getFrame(ecu.fromId, "62f1a0")
        if (frame != null) {
            frame = queryFrame(frame)
            if (frame != null) {
                val field = frame.allFields.get(0)
                setSoftwareValue(idDiag, field, ecu.mnemonic + ", diagVersion")
            }
        }
        frame = getFrame(ecu.fromId, "62f18a")
        if (frame != null) {
            frame = queryFrame(frame)
            if (frame != null) {
                val field = frame.allFields.get(0)
                setSoftwareValue(idSupplier, field, ecu.mnemonic + ", supplier")
            }
        }
        frame = getFrame(ecu.fromId, "62f194")
        if (frame != null) {
            frame = queryFrame(frame)
            if (frame != null) {
                val field = frame.allFields.get(0)
                setSoftwareValue(idSoft, field, ecu.mnemonic + ", soft:")
            }
        }
        frame = getFrame(ecu.fromId, "62f195")
        if (frame != null) {
            frame = queryFrame(frame)
            if (frame != null) {
                val field = frame.allFields.get(0)
                setSoftwareValue(idVersion, field, ecu.mnemonic + ", version:")
            }
        }
    }

    private fun getFrame(fromId: Int, responseId: String): Frame? {
        val frame = Frames.instance.getById(fromId, responseId)
        if (frame == null) {
            MainActivity.getInstance().dropDebugMessage(String.format(Locale.getDefault(), "Frame for this ECU %X.%s not found", fromId, responseId))
            return null
        }
        MainActivity.getInstance().dropDebugMessage(frame.fromIdHex + "." + frame.responseId)
        return frame
    }

    private fun queryFrame(frame: Frame?): Frame? {
        if (frame == null) return null
        val message: Message? = MainActivity.device?.requestFrame(frame) //  field.getFrame());
        if (message == null || message.isError) {
            MainActivity.getInstance().dropDebugMessage((message?.getError() ?: "no device"))
            return null
        }

        MainActivity.debug("msg:" + message.getData())

        message.onMessageCompleteEvent() // set the value of all fields in the frame of this message
        return frame
    }

    private fun setSoftwareValue(id: Int, field: Field?, label: String?) {
        val toDisplay: String
        if (field == null) {
            toDisplay = ""
        } else if (field.isString) {
            toDisplay = label + ":" + field.stringValue
        } else if ((field.getTo() - field.getFrom()) < 8) {
            toDisplay = label + String.format(Locale.getDefault(), ":%02X", field.getValue().toInt())
        } else {
            toDisplay = label + String.format(Locale.getDefault(), ":%04X", field.getValue().toInt())
        }

        if (id == 0) { // log
            log(toDisplay)
            return
        }

        runOnUiThread(
            Runnable {
                val tv = findViewById<TextView?>(id)
                if (tv != null) {
                    tv.text = toDisplay
                }
            },
        )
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

    private fun createDump() {
        dumpInProgress = false

        if (!MainActivity.storageIsAvailable) {
            MainActivity.debug("FirmwareActivity.createDump: SDcard not available")
            return
        }

        // ensure that there is a CanZE Folder in SDcard
        if (!MainActivity.getInstance().isExternalStorageWritable) {
            MainActivity.debug("FirmwareActivity.createDump: SDcard not writeable")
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
        val exportdataFileName = file_path + "Firmwares-" + sdf.format(Calendar.getInstance().getTime()) + ".csv"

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

    private fun keepAlive() {
        if (!MainActivity.isPh2) return // quit ticker if no gateway and no session

        if (Calendar.getInstance().timeInMillis < ticker) return // then, quit if no timeout

        if (MainActivity.isPh2 && MainActivity.pokeSecureGateway) {
            // open the gateway
            MainActivity.device?.requestFrame(Frames.instance.getById(0x18daf1d2, "5003"))
        }
        ticker = ticker + 3000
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

    // UI elements
    private fun displayProgress(on: Boolean, id_spinner: Int, id_button: Int) {
        // remove progress spinners
        runOnUiThread(
            Runnable {
                val pb = findViewById<ProgressBar?>(id_spinner)
                if (pb != null) {
                    pb.visibility = if (on) View.VISIBLE else View.GONE
                }
                val btn = findViewById<Button?>(id_button)
                if (btn != null) {
                    btn.isEnabled = !on
                }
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

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
    }

    override fun onFieldUpdateEvent(field: Field) {
        // do nothing, no fields will ne updated
    }
}
