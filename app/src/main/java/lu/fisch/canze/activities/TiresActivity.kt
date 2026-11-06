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
import android.util.TypedValue
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.annotation.ColorInt
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileReader
import java.io.FileWriter
import java.io.IOException
import java.lang.Double
import kotlin.Array
import kotlin.Boolean
import kotlin.Exception
import kotlin.Int
import kotlin.IntArray
import kotlin.String
import kotlin.arrayOf
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.actors.Message
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

class TiresActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    @ColorInt
    private var baseColor = 0

    @ColorInt
    private var alarmColor = 0
    private val ecu = Ecus.instance.getByMnemonic("BCM")
    private val ecuFromId = if (ecu == null) 0 else ecu.fromId

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tires)

        val typedValue = TypedValue()
        val theme = this.theme
        theme.resolveAttribute(R.attr.colorButtonNormal, typedValue, true)
        baseColor = typedValue.data
        val dark = ((baseColor and 0xff0000) <= 0xa00000)
        alarmColor = if (dark) baseColor + 0x200000 else baseColor - 0x00002020

        // do not display the keyboard immediately
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)

        // set the two button handlers
        var button = findViewById<Button>(R.id.button_TiresRead)
        button.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                (
                    Thread(object : Runnable {
                        override fun run() {
                            buttonRead()
                        }
                    })
                    ).start()
            }
        })

        button = findViewById<Button>(R.id.button_TiresWrite)
        button.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                (
                    Thread(object : Runnable {
                        override fun run() {
                            buttonWrite()
                        }
                    })
                    ).start()
            }
        })

        button = findViewById<Button>(R.id.button_TiresLoadA)
        button.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                load("A")
            }
        })

        button = findViewById<Button>(R.id.button_TiresSaveA)
        button.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                save("A")
            }
        })

        button = findViewById<Button>(R.id.button_TiresLoadB)
        button.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                load("B")
            }
        })

        button = findViewById<Button>(R.id.button_TiresSaveB)
        button.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                save("B")
            }
        })

        button = findViewById<Button>(R.id.button_TiresSwap)
        button.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                buttonSwap()
            }
        })

        tpmsState(-1) // initialize to "no TPMS, but don't Toast that". This ensures disabled fields, also after a rotate
    }

    // set the fields the poller should query
    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        addField(Sid.TpmsState, 1000)
        addField(Sid.TireSpdPresMisadaption, 6000)
        addField(Sid.TireFLState, 6000)
        addField(Sid.TireFLPressure, 6000)
        addField(Sid.TireFRState, 6000)
        addField(Sid.TireFRPressure, 6000)
        addField(Sid.TireRLState, 6000)
        addField(Sid.TireRLPressure, 6000)
        addField(Sid.TireRRState, 6000)
        addField(Sid.TireRRPressure, 6000)
    }

    // fired event when any of the registered fields are getting updated by the device
    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                if (Double.isNaN(field.getValue())) return
                val fieldId = field.sID
                var tv: TextView? = null
                var value: String? = ""
                val intValue = field.getValue().toInt()
                var color = baseColor

                // get the text field
                when (fieldId) {
                    Sid.TpmsState -> {
                        tpmsState(intValue)
                        tv = null
                    }

                    Sid.TireSpdPresMisadaption -> {
                        tv = findViewById<TextView?>(R.id.text_TireSpdPresMisadaption)
                        color = 0 // don't set color
                        value = val_TireSpdPresMisadaption[intValue]
                    }

                    Sid.TireFLState -> {
                        if (intValue < 0 || intValue > 6) return
                        tv = findViewById<TextView?>(R.id.text_TireFLState)
                        if (intValue > 1) color = alarmColor
                        value = if (val_TireState != null) val_TireState[intValue] else ""
                    }

                    Sid.TireFLPressure -> {
                        tv = findViewById<TextView?>(R.id.text_TireFLPressure)
                        value = if (intValue >= 3499) val_Unavailable else ("" + intValue)
                    }

                    Sid.TireFRState -> {
                        if (intValue < 0 || intValue > 6) return
                        tv = findViewById<TextView?>(R.id.text_TireFRState)
                        if (intValue > 1) color = alarmColor
                        value = if (val_TireState != null) val_TireState[intValue] else ""
                    }

                    Sid.TireFRPressure -> {
                        tv = findViewById<TextView?>(R.id.text_TireFRPressure)
                        value = if (intValue >= 3499) val_Unavailable else ("" + intValue)
                    }

                    Sid.TireRLState -> {
                        if (intValue < 0 || intValue > 6) return
                        tv = findViewById<TextView?>(R.id.text_TireRLState)
                        if (intValue > 1) color = alarmColor
                        value = if (val_TireState != null) val_TireState[intValue] else ""
                    }

                    Sid.TireRLPressure -> {
                        tv = findViewById<TextView?>(R.id.text_TireRLPressure)
                        value = if (intValue >= 3499) val_Unavailable else ("" + intValue)
                    }

                    Sid.TireRRState -> {
                        if (intValue < 0 || intValue > 6) return
                        tv = findViewById<TextView?>(R.id.text_TireRRState)
                        if (intValue > 1) color = alarmColor
                        value = if (val_TireState != null) val_TireState[intValue] else ""
                    }

                    Sid.TireRRPressure -> {
                        tv = findViewById<TextView?>(R.id.text_TireRRPressure)
                        value = if (intValue >= 3499) val_Unavailable else ("" + intValue)
                    }
                }
                // set regular new content, all exeptions handled above
                if (tv != null) {
                    tv.setText(value)
                    if (color != 0) tv.setBackgroundColor(color)
                }

                tv = findViewById<TextView?>(R.id.textDebug)
                tv?.text = fieldId
            }
        })
    }

    private fun tpmsState(state: Int) {
        if (state == previousState || ecu == null || ecuFromId == 0 || MainActivity.device == null) return
        previousState = state
        val isEnabled = (state == 1)
        var edittext: EditText
        edittext = findViewById<EditText>(R.id.text_TireFLId)
        edittext.isEnabled = isEnabled
        edittext = findViewById<EditText>(R.id.text_TireFRId)
        edittext.isEnabled = isEnabled
        edittext = findViewById<EditText>(R.id.text_TireRLId)
        edittext.isEnabled = isEnabled
        edittext = findViewById<EditText>(R.id.text_TireRRId)
        edittext.isEnabled = isEnabled
        var button: Button
        button = findViewById<Button>(R.id.button_TiresRead)
        button.isEnabled = isEnabled
        button = findViewById<Button>(R.id.button_TiresWrite)
        button.isEnabled = isEnabled
        button = findViewById<Button>(R.id.button_TiresSaveA)
        button.isEnabled = isEnabled
        button = findViewById<Button>(R.id.button_TiresLoadA)
        button.isEnabled = isEnabled
        button = findViewById<Button>(R.id.button_TiresSaveB)
        button.isEnabled = isEnabled
        button = findViewById<Button>(R.id.button_TiresLoadB)
        button.isEnabled = isEnabled
        button = findViewById<Button>(R.id.button_TiresSwap)
        button.isEnabled = isEnabled
        // do not use !enabled as a rotate will reinitialize the activity, setting state to -1
        if (state == 0) {
            if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Your car has no TPMS system")
        } else if (state == 1) {
            (
                Thread(object : Runnable {
                    override fun run() {
                        buttonRead()
                    }
                })
                ).start()
        }
    }

    private fun ensureFolderThere(): Boolean {
        if (!MainActivity.storageIsAvailable) {
            MainActivity.debug("AllDataActivity.createDump: SDcard not available")
            return false
        }
        if (!MainActivity.getInstance().isExternalStorageWritable) {
            MainActivity.debug("DiagDump: SDcard not writeable")
            return false
        }
        val file_path: String = MainActivity.getInstance().externalFolder

        val dir = File(file_path)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return true
    }

    private fun load(set: String?) {
        val file_path: String = MainActivity.getInstance().externalFolder
        val filename = file_path + "_Tires" + set + ".csv"
        ensureFolderThere()
        try {
            val bufferedReader = BufferedReader(FileReader(filename))
            val line = bufferedReader.readLine()
            bufferedReader.close()
            val idsRead: Array<String?> = line.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
            displayId(R.id.text_TireFLId, idsRead[0])
            displayId(R.id.text_TireFRId, idsRead[1])
            displayId(R.id.text_TireRRId, idsRead[2])
            displayId(R.id.text_TireRLId, idsRead[3])
        } catch (e: IOException) {
            if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Can't access file " + filename)
        } catch (e: ArrayIndexOutOfBoundsException) {
            if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Wrong format in file " + filename)
        }
    }

    private fun save(set: String?) {
        val file_path: String = MainActivity.getInstance().externalFolder
        val filename = file_path + "_Tires" + set + ".csv"
        ensureFolderThere()
        try {
            val line =
                simpleStringParse(R.id.text_TireFLId) + "," + simpleStringParse(R.id.text_TireFRId) + "," + simpleStringParse(R.id.text_TireRRId) + "," +
                    simpleStringParse(R.id.text_TireRLId) +
                    "\n"
            val bufferedWriter = BufferedWriter(FileWriter(filename, false))
            bufferedWriter.append(line)
            bufferedWriter.close()
        } catch (e: IOException) {
            if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Can't access file " + filename)
        }
    }

    private fun displayId(fieldId: Int, `val`: Int) {
        displayId(fieldId, String.format("%06X", `val`))
    }

    private fun displayId(fieldId: Int, `val`: String?) {
        runOnUiThread(object : Runnable {
            override fun run() {
                val et = findViewById<EditText?>(fieldId)
                if (et != null) et.setText(`val`)
            }
        })
    }

    private fun readTpms(idsRead: IntArray) {
        for (i in idsRead.indices) {
            idsRead[i] = 0
        }
        if (ecu == null || ecuFromId == 0) return
        val frame = Frames.instance.getById(ecuFromId, "6171") // get TPMS ids
        if (frame == null) {
            MainActivity.debug("frame does not exist:" + ecu.hexFromId + ".6171")
            return
        }
        if (MainActivity.device == null) return // this should not happen as the fragment checks the device property, but it does

        val message: Message? = MainActivity.device?.injectRequest(frame) // return result message of last request (get TPMS ids)
        if (message == null) {
            if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Could not read TPMS sensors")
            return
        }
        if (message.isError) {
            if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Could not read TPMS sensors:" + message.getError())
            return
        }

        // process the frame by going through all the containing fields
        // setting their values and notifying all listeners (there should be none)
        message.onMessageCompleteEvent()

        // now process all fields in the frame. Select only the ones we are interested in
        for (field in frame.allFields) {
            when (field.getFrom()) {
                24 -> idsRead[0] = field.getValue().toInt()
                48 -> idsRead[1] = field.getValue().toInt()
                72 -> idsRead[2] = field.getValue().toInt()
                96 -> idsRead[3] = field.getValue().toInt()
            }
        }
        bit23on(idsRead)
    }

    private fun buttonRead() {
        val idsRead = IntArray(4)
        readTpms(idsRead)

        if (!isFinishing) {
            // display the fetched values
            displayId(R.id.text_TireFLId, idsRead[0])
            displayId(R.id.text_TireFRId, idsRead[1])
            displayId(R.id.text_TireRRId, idsRead[2])
            displayId(R.id.text_TireRLId, idsRead[3])
            MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "TPMS sensors read")
        }
    }

    private fun simpleIntParse(fieldId: Int): Int {
        try {
            return simpleStringParse(fieldId).toInt(16)
        } catch (e: Exception) {
            return -1
        }
    }

    private fun simpleStringParse(fieldId: Int): String {
        val et = findViewById<EditText?>(fieldId)
        if (et != null) {
            return et.text.toString()
        } else {
            return "-1"
        }
    }

    private fun compareTpms(idsRead: IntArray, idsWrite: IntArray): Boolean {
        for (i in idsRead.indices) {
            if (idsRead[i] == 0) return false
            if (idsWrite[i] == 0) return false
            if (idsRead[i] != idsWrite[i]) return false
        }
        return true
    }

    private fun buttonWrite() {
        val idsWrite = IntArray(4)
        val idsRead = IntArray(4)

        idsWrite[0] = simpleIntParse(R.id.text_TireFLId) // front left / AVG
        idsWrite[1] = simpleIntParse(R.id.text_TireFRId) // front right / AVD
        idsWrite[2] = simpleIntParse(R.id.text_TireRRId) // back right / ARD
        idsWrite[3] = simpleIntParse(R.id.text_TireRLId) // back left / ARG

        bit23on(idsWrite)

        if (ecu == null || ecuFromId == 0) return
        if (idsWrite[0] == -1 || idsWrite[1] == -1 || idsWrite[2] == -1 || idsWrite[3] == -1) {
            MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Those are not all valid hex values")
            return
        }
        if (idsWrite[0] == 0 && idsWrite[1] == 0 && idsWrite[2] == 0 && idsWrite[3] == 0) {
            MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "All values are 0")
            return
        }

        for (retries in 0..2) {
            // write the values
            for (i in idsWrite.indices) {
                if (idsWrite[i] != 0) {
                    val frame = Frame(ecuFromId, 0, ecu, String.format("7b5e%02x%06x", i + 1, idsWrite[i]), null)
                    if (MainActivity.device == null) return // this should not happen as the fragment checks the device property, but it does

                    val message: Message? = MainActivity.device?.injectRequest(frame)
                    if (message == null) {
                        if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Could not write TPMS valve " + i)
                    } else if (message.isError) {
                        if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Could not write TPMS valve " + i + ":" + message.getError())
                    } else if (!message.getData().startsWith("7b5e")) {
                        if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Could not write TPMS valve " + i + ":" + message.getData())
                    } else {
                        if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Wrote TPMS valve " + i)
                    }
                    try {
                        Thread.sleep(250)
                    } catch (e: Exception) {
                        // ignore a sleep exception
                    }
                }
            }

            // now read the values
            readTpms(idsRead)
            if (compareTpms(idsRead, idsWrite)) {
                if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "TPMS sensors written. Read again to verify")
                return
            }
            try {
                Thread.sleep(250)
            } catch (e: Exception) {
                // ignore a sleep exception
            }
        }
        if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Failed to write all TPMS sensors")
    }

    private fun buttonSwap() {
        val ids = IntArray(4)

        ids[0] = simpleIntParse(R.id.text_TireFLId) // front left / AVG
        ids[1] = simpleIntParse(R.id.text_TireFRId) // front right / AVD
        ids[2] = simpleIntParse(R.id.text_TireRRId) // back right / ARD
        ids[3] = simpleIntParse(R.id.text_TireRLId) // back left / ARG

        bit23on(ids)

        displayId(R.id.text_TireFLId, ids[3])
        displayId(R.id.text_TireFRId, ids[2])
        displayId(R.id.text_TireRRId, ids[1])
        displayId(R.id.text_TireRLId, ids[0])
    }

    private fun bit23on(ids: IntArray) {
        for (i in ids.indices) {
            ids[i] = 0x800000 or (ids[i] and 0x7fffff)
        }
    }

    companion object {
        private val val_TireSpdPresMisadaption =
            arrayOf<String?>(MainActivity.getStringSingle(string.default_Ok), MainActivity.getStringSingle(string.default_NotOk))
        private val val_TireState: Array<String?>? = MainActivity.getStringList(R.array.list_TireStatus)
        private val val_Unavailable: String = MainActivity.getStringSingle(string.default_Dash)
        var previousState: Int = -2 // uninitialized
    }
}
