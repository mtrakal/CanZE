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
import android.widget.ProgressBar
import android.widget.TextView
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

class BrakingActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    private var frictionTorque = 0.0
    private var elecBrakeTorque = 0.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_braking)
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        addField(Sid.TotalPotentialResistiveWheelsTorque)
        addField(Sid.FrictionTorque)
        addField(Sid.ElecBrakeTorque)
    }

    // This is the event fired as soon as this the registered fields are
    // getting updated by the corresponding reader class.
    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                val fieldId = field.sID
                var tv: TextView?
                var pb: ProgressBar?

                // get the text field
                when (fieldId) {
                    Sid.TotalPotentialResistiveWheelsTorque -> {
                        val tprwt = -(field.getValue().toInt())
                        pb = findViewById<ProgressBar?>(R.id.MaxBreakTorque)
                        if (pb != null) pb.progress = if (tprwt < 2047) tprwt else 20
                    }

                    Sid.FrictionTorque -> {
                        frictionTorque = field.getValue()
                        pb = findViewById<ProgressBar?>(R.id.pb_diff_friction_torque)
                        pb?.progress = frictionTorque.toInt()
                        tv = findViewById<TextView?>(R.id.text_diff_friction_torque)
                        if (tv != null) tv.text = String.format(Locale.getDefault(), "%.0f" + MainActivity.getStringSingle(string.unit_Nm), frictionTorque)
                        pb = findViewById<ProgressBar?>(R.id.pb_driver_torque_request)
                        pb?.progress = (frictionTorque + elecBrakeTorque).toInt()
                        tv = findViewById<TextView?>(R.id.text_driver_torque_request)
                        if (tv !=
                            null
                        ) {
                            tv.text =
                                String.format(Locale.getDefault(), "%.0f" + MainActivity.getStringSingle(string.unit_Nm), frictionTorque + elecBrakeTorque)
                        }
                    }

                    Sid.ElecBrakeTorque -> {
                        elecBrakeTorque = field.getValue()
                        pb = findViewById<ProgressBar?>(R.id.pb_ElecBrakeWheelsTorqueApplied)
                        pb?.progress = elecBrakeTorque.toInt()
                        tv = findViewById<TextView?>(R.id.text_ElecBrakeWheelsTorqueApplied)
                        if (tv != null) tv.text = String.format(Locale.getDefault(), "%.0f" + MainActivity.getStringSingle(string.unit_Nm), elecBrakeTorque)
                        pb = findViewById<ProgressBar?>(R.id.pb_driver_torque_request)
                        pb?.progress = (frictionTorque + elecBrakeTorque).toInt()
                        tv = findViewById<TextView?>(R.id.text_driver_torque_request)
                        if (tv !=
                            null
                        ) {
                            tv.text =
                                String.format(Locale.getDefault(), "%.0f" + MainActivity.getStringSingle(string.unit_Nm), frictionTorque + elecBrakeTorque)
                        }
                    }
                }
            }
        })
    }
}
