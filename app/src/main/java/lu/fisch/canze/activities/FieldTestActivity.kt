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
import java.lang.String
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.actors.Field
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

class FieldTestActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    // private static final String SID_11 = "7ec.623451.24"; // Total Hydraulic brake wheels torque request
    // private static final String SID_12 = "7ec.623455.24";
    // private static final String SID_13 = "7ec.623457.24";
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fieldtest)
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        addField(SID_1)
        addField(SID_2)
        addField(SID_3)
        addField(SID_4)
        // addField(SID_11);
        // addField(SID_12);
        // addField(SID_13);
    }

    // This is the event fired as soon as this the registered fields are
    // getting updated by the corresponding reader class.
    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                val fieldId = field.sID
                var `val` = field.getValue()
                var tv: TextView? = null
                var pb: ProgressBar? = null

                // get the text field
                when (fieldId) {
                    SID_1 -> {
                        tv = findViewById<TextView?>(R.id.tv_test_1)
                        pb = findViewById<ProgressBar?>(R.id.pb_test_1)
                        `val` *= MainActivity.reduction
                    }

                    SID_2 -> {
                        tv = findViewById<TextView?>(R.id.tv_test_2)
                        pb = findViewById<ProgressBar?>(R.id.pb_test_2)
                        `val` *= MainActivity.reduction
                    }

                    SID_3 -> {
                        tv = findViewById<TextView?>(R.id.tv_test_3)
                        pb = findViewById<ProgressBar?>(R.id.pb_test_3)
                    }

                    SID_4 -> {
                        tv = findViewById<TextView?>(R.id.tv_test_4)
                        pb = findViewById<ProgressBar?>(R.id.pb_test_4)
                    }
                }
                // set regular new content, all exceptions handled above
                if (tv != null) {
                    tv.text = String.format(Locale.getDefault(), "%s:%." + field.decimals + "f%s\n", field.name, field.getValue(), field.getUnit())
                }
                if (pb != null) {
                    pb.progress = (`val`).toInt()
                }
            }
        })
    }

    companion object {
        // ISO-TP data
        private const val SID_1 = "77e.623025.24" // PEBTorque ==>>> total torque, positive or negative, on the motor axle
        private const val SID_2 = "7ec.622247.24" // Minimum effective torque that can be requested to the electrical motor (EM) ==> this is the blue bar, negative value

        // private static final String SID_2 = "7ec.622243.24"; // Final effective torque request to the electric motor (EM) ==> Same but only braking, becomes -2048 when not braking/coasting
        private const val SID_3 = "7ec.62202e.24" // Pedal

        // private static final String SID_3 = "7ec.622246.24"; // Electrical motor (EM) maximum effective torque available ==> not usable
        // private static final String SID_4 = "7ec.622245.24"; // Limited electrical motor (EM) effective torque setpoint
        private const val SID_4 = "7bc.624b7d.28" // Total Hydraulic brake wheels torque request
    }
}
