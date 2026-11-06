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

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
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
import lu.fisch.canze.actors.Dtcs
import lu.fisch.canze.actors.Ecu
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.actors.Message
import lu.fisch.canze.actors.StoppableThread
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance

class DtcActivity : CanzeActivity() {
    // List, or clear, DTC's. This is done on a per ECU basis
    private var textView: TextView? = null
    private var bufferedDumpWriter: BufferedWriter? = null
    private var dumpInProgress = false

    private var queryThread: StoppableThread? = null
    private var ticker: Long = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dtc)

        textView = findViewById<TextView>(R.id.textResult)

        // add all ECUs to the pull down list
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
                arrayAdapter.add(ecu.mnemonic) // only list real, known, reachable ECUs
            }
        }
        // display the list
        val spinnerEcu = findViewById<Spinner>(R.id.ecuList)
        spinnerEcu.adapter = arrayAdapter

        // bind code to button2
        val btnQuery = findViewById<Button>(R.id.ecuQuery)
        btnQuery.setOnClickListener(View.OnClickListener { v: View? -> doQueryEcu(Ecus.instance.getByMnemonic(spinnerEcu.selectedItem.toString())) })

        val btnClear = findViewById<Button>(R.id.ecuClear)
        btnClear.setOnClickListener(View.OnClickListener { v: View? -> doClearEcu(Ecus.instance.getByMnemonic(spinnerEcu.selectedItem.toString())) })

        // stop the poller
        Thread(
            Runnable {
                appendResult(string.message_PollerStopping)
                if (MainActivity.device != null) {
                    // stop the poller thread
                    MainActivity.device?.stopAndJoin()
                }

                if (MainActivity.device?.isConnected != true) {
                    appendResult(string.message_NoConnection)
                    return@Runnable
                }
                appendResult(MainActivity.getStringSingle(string.message_Ready))
            },
        ).start()
    }

    override fun initListeners() {
        // the poller is stopped. No fields will be updated
    }

    // initialize the keeplive timer
    private fun testerKeepalive() {
        ticker = Calendar.getInstance().timeInMillis
    }

    // check if we need to ie keep the gateway open, keep diadnostic sessions, testerpresent, etc
    private fun testerKeepalive(ecu: Ecu) {
        if (!ecu.sessionRequired && !MainActivity.isPh2) return // quit ticker if no gateway and no session

        if (Calendar.getInstance().timeInMillis < ticker) return // then, quit if no timeout

        if (MainActivity.isPh2 && MainActivity.pokeSecureGateway) {
            // open the gateway
            MainActivity.device?.requestFrame(Frames.instance.getById(0x18daf1d2, "5003"))
        }
        // TODO: we should use KeepAlive here
        MainActivity.device?.requestFrame(Frames.instance.getById(ecu.fromId, ecu.startDiag))
        ticker = ticker + 3000
    }

    private fun testerInit(ecu: Ecu): Boolean {
        if (!ecu.sessionRequired) return true
        val filter = Integer.toHexString(ecu.fromId)
        // we are a testerInit
        appendResult(MainActivity.getStringSingle(string.message_StartTestSession) + " (testerInit)\n")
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
                    appendResult("Start Diag Session, unexpected result [" + backRes + "]\n")
                }
            } else {
                appendResult("Start Diag Session, error result [" + (message?.getError() ?: "no device") + "]\n")
            }
        } else {
            appendResult(string.message_NoTestSessionField)
        }
        return false
    }

    private fun doQueryEcu(ecu: Ecu?) {
        clearResult()

        if (ecu == null) {
            appendResult("No ECU selected\n")
            return
        }

        appendResult("Query " + ecu.name + " (renault ID:" + ecu.renaultId + ")\n")

        // here initialize this particular ECU diagnostics fields
        try {
            // Object diagEcu = Class.forName("lu.fisch.canze.actors.EcuDiag" + ecu.getMnemonic()).newInstance();
            // java.lang.reflect.Method methodLoad;

            // methodLoad = diagEcu.getClass().getMethod("load");
            // methodLoad.invoke(diagEcu);

            Frames.instance.load(ecu)
            Fields.instance.load(MainActivity.assetPrefix + ecu.mnemonic + "_Fields.csv")
            Dtcs.instance.load(MainActivity.assetPrefix + ecu.mnemonic + "_Dtcs.csv", MainActivity.assetPrefix + ecu.mnemonic + "_Tests.csv")
        } catch (e: Exception) {
            appendResult(string.message_NoEcuDefinition)
            // Reload the default frame & timings
            Frames.instance.load()
            Fields.instance.load()
            // Don't care about DTC's and tests
        }

        // re-initialize the device
        appendResult(string.message_SendingInit)

        // try to stop previous thread
        if (queryThread?.isAlive == true) {
            queryThread?.tryToStop()
            try {
                queryThread?.join()
            } catch (e: Exception) {
                Crashlytics.logException(e)
                MainActivity.debug(e.message)
            }
        }

        queryThread = StoppableThread(
            Runnable {
                var field: Field?
                val filter: String?
                var message: Message?
                var backRes: String?

                if (MainActivity.device == null) {
                    appendResult(string.message_NoConnection)
                    return@Runnable
                }

                if (MainActivity.device?.initDevice(1) != true) {
                    appendResult(string.message_InitFailed)
                    return@Runnable
                }

                // still trying desperately to get to the BCB!!!1
                if (!testerInit(ecu)) {
                    appendResult(string.message_InitFailed)
                    return@Runnable
                }

                // get the from ID from the selected ECU
                filter = Integer.toHexString(ecu.fromId)

                var onePrinted = false
                for (getDtc in ecu.getDtcs.split(";")) {
                    testerKeepalive(ecu)
                    // compile the field query and get the Field object
                    appendResult(MainActivity.getStringSingle(string.message_GetDtcs) + getDtc + "]\n")
                    field = Fields.instance.getBySID(filter + "." + getDtc + ".16") // get DTC
                    if (field != null) {
                        // query the Field
                        message = MainActivity.device?.requestFrame(field.frame)
                        if (message != null && !message.isError) {
                            // check the response
                            backRes = message.getData()
                            if (backRes.startsWith("59")) {
                                // loop trough all DTC's
                                // format of the message is
                                // blocks of 4 bytes
                                //   first 2 bytes is the DTC
                                //     first nibble of DTC is th P0 etc encoding, but we are nit using that
                                //   next byte is the test that triggered the DTC
                                //   next byte contains the flags
                                // All decoding is done in the Dtcs class

                                var i = 6
                                while (i < backRes.length - 7) {
                                    // see if we need to stop right now
                                    if ((Thread.currentThread() as StoppableThread).isStopped) return@Runnable

                                    try {
                                        val flags = backRes.substring(i + 6, i + 8).toInt(16)
                                        // exclude 50 / 10 as it means something like "I have this DTC code, but I have never tested it"
                                        if (flags != 0x50 && flags != 0x10) {
                                            onePrinted = true
                                            appendResult(
                                                (
                                                    "\n*** DTC" + backRes.substring(
                                                        i,
                                                        i + 6,
                                                    ) + " (" + Dtcs.instance.getDisplayCodeById(backRes.substring(i, i + 6)) +
                                                        ") ***\n" +
                                                        Dtcs.instance.getDescriptionById(backRes.substring(i, i + 6)) +
                                                        "\nFlags:" + Dtcs.instance.getFlagDescription(flags)
                                                    ),
                                            )
                                        }
                                    } catch (e: Exception) {
                                        onePrinted = true
                                        appendResult(
                                            (
                                                "\n*** DTC uninterpretable;" + backRes.substring(i, i + 8) + ") ***\n" +
                                                    e.message
                                                ),
                                        )
                                    }
                                    i += 8
                                }
                            } else {
                                appendResult(MainActivity.getStringSingle(string.message_UnexpectedResult) + backRes + "]\n")
                            }
                        } else {
                            appendResult(MainActivity.getStringSingle(string.message_UnexpectedResult) + (message?.getError() ?: "no device") + "]\n")
                        }
                    } else {
                        appendResult(string.message_NoGetDtcsField)
                    }
                }
                if (!onePrinted) appendResult(string.message_NoActiveDtcs)
            },
        )
        queryThread?.start()
    }

    private fun doClearEcu(ecu: Ecu?) {
        clearResult()

        if (ecu == null) {
            appendResult("No ECU selected\n")
            return
        }

        appendResult(MainActivity.getStringSingle(string.message_clear) + ecu.name + " (renault ID:" + ecu.renaultId + ")\n")

        // here initialize this particular ECU diagnostics fields
        try {
            // Object diagEcu = Class.forName("lu.fisch.canze.actors.EcuDiag" + ecu.getMnemonic()).newInstance();
            // java.lang.reflect.Method methodLoad;

            // methodLoad = diagEcu.getClass().getMethod("load");
            // methodLoad.invoke(diagEcu);

            Frames.instance.load(ecu)
            Fields.instance.load(MainActivity.assetPrefix + ecu.mnemonic + "_Fields.csv")
        } catch (e: Exception) {
            appendResult(string.message_NoEcuDefinition)
            // Reload the default frame & timings
            Frames.instance.load()
            Fields.instance.load()
            // Don't care about DTC's and tests
        }

        // re-initialize the device
        appendResult(string.message_SendingInit)

        // try to stop previous thread
        if (queryThread?.isAlive == true) {
            queryThread?.tryToStop()
            try {
                queryThread?.join()
            } catch (e: Exception) {
                MainActivity.debug(e.message)
            }
        }

        queryThread = StoppableThread(
            Runnable {
                val field: Field?
                val frame: Frame?
                val filter: String?

                // get the from ID from the selected ECU
                filter = Integer.toHexString(ecu.fromId)

                // compile the field query and get the Field object
                field = Fields.instance.getBySID(filter + ".54ffffff.0") // get DTC Clear
                if (field == null) {
                    appendResult(string.message_NoClearDtcField)
                    return@Runnable
                }
                frame = field.frame

                // re-initialize the device
                appendResult(string.message_SendingInit)
                if (MainActivity.device?.initDevice(1) != true) {
                    appendResult(string.message_InitFailed)
                    return@Runnable
                }

                testerInit(ecu)
                testerKeepalive()

                // query the Field
                val message: Message? = MainActivity.device?.requestFrame(frame)
                if (message == null || message.isError) {
                    appendResult((message?.getError() ?: "no device"))
                    return@Runnable
                }

                val backRes = message.getData()
                // check the response
                if (!backRes.startsWith("54")) {
                    appendResult(MainActivity.getStringSingle(string.message_UnexpectedResult) + backRes + "]\n")
                    return@Runnable
                }
                appendResult(string.message_ClearSuccessful)
            },
        )
        queryThread?.start()
    }

    // Ensure all UI updates are done on the UiThread
    private fun clearResult() {
        runOnUiThread(Runnable { textView?.text = "" })
    }

    private fun appendResult(str: String?) {
        if (dumpInProgress) log(str)
        runOnUiThread(Runnable { textView?.append(str) })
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
        val sdf = SimpleDateFormat(MainActivity.getStringSingle(string.format_YMDHMS), Locale.getDefault())

        // ensure that there is a CanZE Folder in SDcard
        if (!MainActivity.getInstance().isExternalStorageWritable) {
            MainActivity.debug("DiagDump: SDcard not writeable")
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

        // SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss");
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
            }
        }

        try {
            // BufferedWriter for performance, true to set append to file flag
            bufferedDumpWriter = BufferedWriter(FileWriter(logFile, true))
            dumpInProgress = true
            MainActivity.toast(MainActivity.TOAST_NONE.toInt(), MainActivity.getStringSingle(string.format_DumpWriting), exportdataFileName)
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    private fun closeDump() {
        try {
            if (dumpInProgress) {
                bufferedDumpWriter?.close()
                if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Done.") // resources
            }
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    // UI elements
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
