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
import android.widget.TextView
import java.io.File
import java.lang.Double
import java.util.Locale
import kotlin.Boolean
import kotlin.Exception
import kotlin.String
import kotlin.collections.ArrayList
import kotlin.collections.HashMap
import kotlin.collections.indices
import kotlin.collections.plus
import kotlin.plus
import kotlin.sequences.plus
import kotlin.text.format
import kotlin.text.plus
import kotlin.text.substring
import kotlin.text.toInt
import lu.fisch.canze.R
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

class ResearchActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    var fields: ArrayList<Field> = ArrayList()
    private val viewsBySid = HashMap<String?, TextView?>()
    private val savedFieldLogMode: Boolean = MainActivity.fieldLogMode
    private var firstEmptyRow = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_research)

        // stop the poller thread
        if (MainActivity.device != null) {
            MainActivity.device?.stopAndJoin()
        }

        // get to the _research.csv file
        if (!MainActivity.storageIsAvailable) {
            MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Research.onCreate: SDcard not available")
            finish()
            return
        }
        if (!MainActivity.getInstance().isExternalStorageWritable) {
            MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Research.onCreate: SDcard not writeable")
            finish()
            return
        }
        val importFieldsFileName: String = MainActivity.getInstance().externalFolder + "_Research.csv"
        val fieldsFile = File(importFieldsFileName)
        if (!fieldsFile.exists()) {
            MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Research.onCreate: " + importFieldsFileName + " does not exist")
            finish()
            return
        }

        // load the data
        // reloading the frames is essential as it removes earlier linked fields so those fields
        // are no longer updated, leading to all sort of extra log entries
        Frames.instance.load()
        // load the frame definition
        try {
            Fields.instance.load(importFieldsFileName)
        } catch (e: Exception) {
            MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Research.onCreate: could not load " + importFieldsFileName)
            Fields.instance.load()
            finish()
            return
        }

        // force field logging mode on (previous mode was already saved)
        MainActivity.fieldLogMode = true

        // start the poller
        if (MainActivity.device != null) {
            MainActivity.device?.initConnection()
            MainActivity.getInstance().registerApplicationFields()
        }

        // add to the screen and build index viewsBySid
        fields = Fields.instance.allFields
        var tv: TextView?
        firstEmptyRow = 0
        while (firstEmptyRow < fields.size) {
            val field = fields.get(firstEmptyRow)
            if (field != null) {
                // we only display the first 20, but note if there are more, they are logged
                if (firstEmptyRow <= 19) {
                    fillView("textResL" + ("0" + firstEmptyRow).substring(if (firstEmptyRow < 10) 0 else 1), field.name + " (" + field.getUnit() + ")")
                    tv =
                        findViewById<TextView?>(
                            resources.getIdentifier(
                                "textResV" + ("0" + firstEmptyRow).substring(
                                    if (firstEmptyRow <
                                        10
                                    ) {
                                        0
                                    } else {
                                        1
                                    },
                                ),
                                "id",
                                packageName,
                            ),
                        )
                    fillView(tv, "-")
                    viewsBySid.put(field.sID, tv)
                }
            }
            firstEmptyRow++
        }
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        // simply make this activity a listener to all fields
        for (i in fields.indices) {
            val f = fields.get(i)
            if (f != null) {
                addField(f)
            }
        }
    }

    // helper function to put a msg in a textview, identified by it's id string
    private fun fillView(id: String?, msg: String?) {
        val tv = findViewById<TextView?>(resources.getIdentifier(id, "id", packageName))
        fillView(tv, msg)
    }

    // helper function to put a msg in a textview
    private fun fillView(tv: TextView?, msg: String?) {
        if (tv == null) return
        runOnUiThread(object : Runnable {
            override fun run() {
                tv.setText(msg)
            }
        })
    }

    // this event is fired for every field that has been registered when it has been updated
    override fun onFieldUpdateEvent(field: Field) {
        // get the corresponding textview
        var tv = viewsBySid.get(field.sID)

        // this code is added to add stray fields to the screen. This happened earlier when the
        // frames were not cleared, but should not happen anymore
        if (tv == null && firstEmptyRow <= 19) {
            fillView("textResL" + ("0" + firstEmptyRow).substring(if (firstEmptyRow < 10) 0 else 1), field.name + "(" + field.getUnit() + ")")
            tv =
                findViewById<TextView?>(
                    resources.getIdentifier(
                        "textResV" + ("0" + firstEmptyRow).substring(
                            if (firstEmptyRow <
                                10
                            ) {
                                0
                            } else {
                                1
                            },
                        ),
                        "id",
                        packageName,
                    ),
                )
            viewsBySid.put(field.sID, tv)
            firstEmptyRow++
        }

        // display the value. We ignore the list setting and will display those as numeric (index) values
        if (field.isString) {
            fillView(tv, field.stringValue)
        } else {
            val `val` = field.getValue()
            fillView(tv, if (Double.isNaN(`val`)) "Nan" else String.format(Locale.getDefault(), "%." + field.decimals + "f", `val`))
        }
    }

    override fun onDestroy() {
        MainActivity.debug("Research.onDestroy")

        // stop the poller
        if (MainActivity.device != null) {
            MainActivity.device?.stopAndJoin()
        }

        // Reload default data
        Frames.instance.load()
        Fields.instance.load()

        // restore field logging mode
        MainActivity.fieldLogMode = savedFieldLogMode

        // restart the poller
        if (MainActivity.device != null) {
            MainActivity.device?.initConnection()
            MainActivity.getInstance().registerApplicationFields()
        }

        super.onDestroy()
    }
}
