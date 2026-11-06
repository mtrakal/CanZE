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
import lu.fisch.canze.R
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid

class DashActivity : CanzeActivity() {
    public override fun initListeners() {
        addField(Sid.TotalPotentialResistiveWheelsTorque, 7200)
        //addField(Sid.Instant_Consumption, 0);
        addField(Sid.TotalPositiveTorque, 0)
        addField(Sid.TotalNegativeTorque, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dash)
    }

    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                val fieldId = field.sID
                val pb: ProgressBar?
                val tv: TextView?
                var consumption: Double

                when (fieldId) {
                    Sid.TotalPotentialResistiveWheelsTorque -> {
                        val tprwt = -(field.getValue().toInt())
                        pb = findViewById<ProgressBar?>(R.id.MaxBrakeTorque)
                        if (pb != null) pb.setProgress(if (tprwt < 2047) tprwt else 10)
                        tv = null // findViewById(R.id.textTPRWT);
                    }

                    Sid.TotalNegativeTorque -> {
                        pb = findViewById<ProgressBar?>(R.id.pb_driver_torque_request)
                        if (pb != null) pb.setProgress(field.getValue().toInt())
                        tv = null
                    }

                    Sid.TotalPositiveTorque -> {
                        pb = findViewById<ProgressBar?>(R.id.MeanEffectiveAccTorque)
                        pb?.setProgress(field.getValue().toInt()) // --> translate from motor torque to wheel torque
                    }
                }
            }
        })
    }
}
