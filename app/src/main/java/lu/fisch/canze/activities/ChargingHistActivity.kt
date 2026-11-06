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
import java.lang.Double
import java.util.Locale
import kotlin.Array
import kotlin.Int
import kotlin.String
import lu.fisch.canze.R
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

// If you want to monitor changes, you must add a FieldListener to the fields.
// For the simple activity, the easiest way is to implement it in the actitviy itself.
class ChargingHistActivity : CanzeActivity(), FieldListener, DebugListener {
    private val charging_HistEnd: Array<String?>? = MainActivity.getStringList(R.array.list_ChargingHistEnd)
    private val charging_HistTyp: Array<String?>? = MainActivity.getStringList(R.array.list_ChargingHistTyp)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_charginghist)
    }

    override fun initListeners() {
        var sid: String?
        MainActivity.getInstance().setDebugListener(this)
        for (i in 0..9) {
            sid = Sid.Preamble_KM + (240 - i * 24)
            addField(sid)
            sid = Sid.Preamble_END + (96 - i * 8)
            addField(sid)
            sid = Sid.Preamble_TYP + (96 - i * 8)
            addField(sid)
            sid = Sid.Preamble_SOC + (168 - i * 16)
            addField(sid)
            sid = Sid.Preamble_TMP + (96 - i * 8)
            addField(sid)
            sid = Sid.Preamble_DUR + (168 - i * 16)
            addField(sid)
        }
        addField(Sid.Total_kWh)
        addField(Sid.Counter_Full)
        addField(Sid.Counter_Partial)

        if (MainActivity.isPh2) {
            addField(Sid.Total_Regen_kWh)
        } else if (MainActivity.isSpring) {
            addField(Sid.Total_Spring_Regen_kWh)
        }
    }

    // This event is fired as soon as any registered field is set through its setValue() method
    // by the Message.onMessageCompleteEvent event.
    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                val sidPreamble = field.sID.substring(0, 11) // 7e4.2233D4.
                val startBit = field.sID.substring(11) // 240 = 0 etc
                val `val` = field.getValue()
                var tv: TextView? = null
                val value: Int

                // get the text column, select the row through the bit position
                when (sidPreamble) {
                    Sid.Preamble_KM -> tv = findViewById<TextView?>(getResources().getIdentifier("textKM" + ((264 - startBit.toInt()) / 24), "id", getPackageName()))
                    Sid.Preamble_END -> {
                        tv = findViewById<TextView?>(getResources().getIdentifier("textEND" + ((104 - startBit.toInt()) / 8), "id", getPackageName()))
                        value = `val`.toInt()
                        if (tv != null) {
                            if (!Double.isNaN(`val`) && charging_HistEnd != null && value >= 0 && value < charging_HistEnd.size) {
                                tv.setText(charging_HistEnd[value])
                            } else {
                                tv.setText("---")
                            }
                        }
                        tv = null
                    }

                    Sid.Preamble_TYP -> {
                        tv = findViewById<TextView?>(getResources().getIdentifier("textTYP" + ((104 - startBit.toInt()) / 8), "id", getPackageName()))
                        value = `val`.toInt()
                        if (tv != null) {
                            if (!Double.isNaN(`val`) && charging_HistTyp != null && value >= 0 && value < charging_HistTyp.size) {
                                tv.setText(charging_HistTyp[value])
                            } else {
                                tv.setText("---")
                            }
                        }
                        tv = null
                    }

                    Sid.Preamble_SOC -> tv = findViewById<TextView?>(getResources().getIdentifier("textSOC" + ((184 - startBit.toInt()) / 16), "id", getPackageName()))
                    Sid.Preamble_TMP -> tv = findViewById<TextView?>(getResources().getIdentifier("textTMP" + ((104 - startBit.toInt()) / 8), "id", getPackageName()))
                    Sid.Preamble_DUR -> tv = findViewById<TextView?>(getResources().getIdentifier("textDUR" + ((184 - startBit.toInt()) / 16), "id", getPackageName()))
                    else -> when (field.sID) {
                        Sid.Total_kWh -> tv = findViewById<TextView?>(R.id.textTotKwh)
                        Sid.Total_Regen_kWh, Sid.Total_Spring_Regen_kWh -> tv = findViewById<TextView?>(R.id.textTotKwhRegen)
                        Sid.Counter_Full -> tv = findViewById<TextView?>(R.id.textCountFull)
                        Sid.Counter_Partial -> tv = findViewById<TextView?>(R.id.textCountPartial)
                    }

                }
                // set regular new content, all exeptions handled above
                if (tv != null) {
                    tv.setText(if (Double.isNaN(`val`)) "" else String.format(Locale.getDefault(), "%.0f", `val`))
                }
            }
        })
    }
}
