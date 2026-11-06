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
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

// If you want to monitor changes, you must add a FieldListener to the fields.
// For the simple activity, the easiest way is to implement it in the actitviy itself.
class AuxBattTechActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    // private final String[] charging_Status = MainActivity.getStringList(R.array.list_ChargingStatus2);
    private val vehicle_Status: Array<String?>? = MainActivity.getStringList(
        if (MainActivity.isPh2 || MainActivity.isSpring) {
            R.array.list_VehicleStatePh2
        } else {
            R.array.list_VehicleState
        },
    )
    private val aux_Status: Array<String?>? = MainActivity.getStringList(R.array.list_AuxStatus)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_auxbatt)
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        addField(Sid.Aux12V, 2000)
        addField(Sid.Aux12A, 1000)
        addField(Sid.DcLoad, 1000)
        addField(Sid.AuxStatus, 1000)
        addField(Sid.VehicleState)
        // addField(Sid.ChargingStatusDisplay, 1000);
        addField(Sid.VoltageUnderLoad, 6000)
        addField(Sid.CurrentUnderLoad, 6000)
    }

    // This is the event fired as soon as this the registered fields are
    // getting updated by the corresponding reader class.
    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                val fieldId = field.sID
                var tv: TextView? = null
                val value: Int

                // get the text field
                when (fieldId) {
                    Sid.Aux12V -> tv = findViewById<TextView?>(R.id.text12V)

                    Sid.Aux12A -> tv = findViewById<TextView?>(R.id.text12A)

                    Sid.DcLoad -> tv = findViewById<TextView?>(R.id.textDcLoad)

                    Sid.AuxStatus -> {
                        tv = findViewById<TextView?>(R.id.textAuxStatus)
                        value = field.getValue().toInt()
                        if (tv != null && aux_Status != null && value >= 0 && value <= 7) tv.setText(aux_Status[value])
                        tv = null
                    }

                    Sid.VehicleState -> {
                        tv = findViewById<TextView?>(R.id.text_vehicle_state)
                        value = field.getValue().toInt()
                        if (tv != null && vehicle_Status != null && value >= 0 && value <= 7) tv.setText(vehicle_Status[value])
                        tv = null
                    }

                    Sid.VoltageUnderLoad -> tv = findViewById<TextView?>(R.id.textVoltageLoad)

                    Sid.CurrentUnderLoad -> tv = findViewById<TextView?>(R.id.textCurrentLoad)
                }
                // set regular new content, all exeptions handled above
                if (tv != null) {
                    tv.text = String.format(Locale.getDefault(), "%.1f", field.getValue())
                }
            }
        })
    }
}
