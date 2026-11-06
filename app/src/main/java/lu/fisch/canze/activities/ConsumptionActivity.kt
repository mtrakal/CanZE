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

import android.graphics.Point
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TableRow
import android.widget.TextView
import java.lang.Double
import java.util.Locale
import kotlin.String
import kotlin.math.max
import kotlin.math.min
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

class ConsumptionActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    private val coasting_Torque = 0
    private val driverBrakeWheel_Torque_Request = 0
    private var posTorque = 0
    private var negTorque = 0

    public override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        addField(Sid.TotalPositiveTorque)
        addField(Sid.TotalNegativeTorque)
        addField(Sid.TotalPotentialResistiveWheelsTorque, 7200)
        addField(Sid.Instant_Consumption, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // dash = 1280x400
        val display = windowManager.defaultDisplay
        val size = Point()
        display.getSize(size)
        val width = size.x.toFloat()
        var height = size.y.toFloat()
        // width = width / getResources().getDisplayMetrics().scaledDensity;
        height = height / resources.displayMetrics.scaledDensity

        if (height < 480 || width < 480) {
            setContentView(R.layout.activity_consumption_dash)
        } else {
            if (MainActivity.milesMode) {
                setContentView(R.layout.activity_consumption_mi)
                if (MainActivity.isPh2) {
                    val tr: TableRow
                    tr = findViewById<TableRow>(R.id.tableRowRangeMi)
                    tr.visibility = View.GONE
                    tr.isEnabled = false
                }
            } else {
                setContentView(R.layout.activity_consumption)
                if (MainActivity.isPh2) {
                    val tr: TableRow
                    tr = findViewById<TableRow>(R.id.tableRowRange)
                    tr.visibility = View.GONE
                    tr.isEnabled = false
                }
            }
        }
    }

    /** */
    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                val fieldId = field.sID
                val pb: ProgressBar?
                val tv: TextView?

                when (fieldId) {
                    Sid.TotalPositiveTorque -> {
                        posTorque = (field.getValue()).toInt()
                        pb = findViewById<ProgressBar?>(R.id.MeanEffectiveAccTorque)
                        pb?.progress = posTorque
                        tv = findViewById<TextView?>(R.id.text_wheel_torque)
                        if (tv != null) tv.text = (posTorque - negTorque).toString() + " " + field.getUnit()
                    }

                    Sid.TotalNegativeTorque -> {
                        negTorque = (field.getValue()).toInt()
                        pb = findViewById<ProgressBar?>(R.id.pb_driver_torque_request)
                        pb?.progress = negTorque
                        tv = findViewById<TextView?>(R.id.text_wheel_torque)
                        if (tv != null) tv.text = (posTorque - negTorque).toString() + " " + field.getUnit()
                    }

                    Sid.TotalPotentialResistiveWheelsTorque -> {
                        val tprwt = -(field.getValue().toInt())
                        pb = findViewById<ProgressBar?>(R.id.MaxBreakTorque)
                        if (pb != null) pb.progress = if (tprwt < 2047) tprwt else 10
                    }

                    Sid.Instant_Consumption -> {
                        val consumptionDbl = field.getValue()
                        val consumptionInt = consumptionDbl.toInt()
                        tv = findViewById<TextView?>(R.id.text_instant_consumption_negative)
                        if (!Double.isNaN(consumptionDbl)) {
                            // progress bars are rescaled to miles by the layout
                            (findViewById<View?>(R.id.pb_instant_consumption_negative) as ProgressBar).progress = -(min(0, consumptionInt))
                            (findViewById<View?>(R.id.pb_instant_consumption_positive) as ProgressBar).progress = max(0, consumptionInt)
                            if (!MainActivity.milesMode) {
                                tv?.text = consumptionInt.toString() + " " + field.getUnit()
                            } else if (consumptionDbl != 0.0) { // consumption is now in kWh/100mi, so rescale progress bar
                                // display the value in imperial format (100 / consumption, meaning mi/kwh)
                                tv?.text =
                                    String.format(
                                        Locale.getDefault(),
                                        "%.2f %s",
                                        (100.0 / consumptionDbl),
                                        MainActivity.getStringSingle(string.unit_ConsumptionMiAlt),
                                    )
                            } else {
                                tv?.text = "-"
                            }
                        } else {
                            tv?.text = "-"
                        }
                    }
                }
            }
        })
    }
}
