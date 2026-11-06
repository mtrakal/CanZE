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
import android.view.Gravity
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import java.lang.Double
import java.util.Locale
import kotlin.Array
import kotlin.Boolean
import kotlin.Int
import kotlin.String
import kotlin.arrayOf
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

/**
 * One screen with the most useful values. Idea from the CanZE+ fork (Dacia Spring support).
 * Only rows whose field exists for the selected car are shown; a row may name several SIDs,
 * the first one the car knows is used (e.g. the odometer comes from the cluster on the Spring
 * and from the EVC on the ZOE).
 */
class SummaryActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    private class Row(val label: Int, val withUnit: Boolean, vararg val sids: String) {
        var value: TextView? = null
    }

    private val rows = arrayOf<Row>(
        Row(string.label_UserSOC, false, Sid.UserSoC),
        Row(string.label_RealSoC, false, Sid.RealSoC),
        Row(string.label_HVSoC, false, Sid.HVSoC),
        Row(string.label_AvEner, false, Sid.AvailableEnergy),
        Row(string.label_Range, true, Sid.RangeEstimate),
        Row(string.label_SOH, false, Sid.SOHAvg, Sid.SOH),
        Row(string.label_HvTemp, false, Sid.HvTemp),
        Row(string.label_Speed, true, Sid.RealSpeed),
        Row(string.label_DcPwr, false, Sid.DcPowerOut),
        Row(string.label_TripDistance, true, Sid.TripMeterB),
        Row(string.label_TripEnergy, false, Sid.TripEnergyB),
        Row(string.label_TripConsumption, true), // computed from the two rows above
        Row(string.label_Odometer, true, Sid.RealOdometer, Sid.EVC_Odometer),
        Row(string.label_OutsideTemp, false, Sid.ExternalTemp, OUTSIDE_TEMP_HVAC),
    )
    private val rowsBySid: MutableMap<String?, Row?> = HashMap<String?, Row?>()
    private var tripConsumption: Row? = null
    private var tripDistance = Double.NaN
    private var tripEnergy = Double.NaN

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_summary)
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        val table = findViewById<TableLayout>(R.id.tableSummary)
        table.removeAllViews()
        rowsBySid.clear()
        tripConsumption = null
        tripDistance = Double.NaN
        tripEnergy = Double.NaN

        for (row in rows) {
            if (row.label == string.label_TripConsumption) {
                if (rowsBySid.containsKey(Sid.TripMeterB) && rowsBySid.containsKey(Sid.TripEnergyB)) {
                    row.value = addRow(table, row.label)
                    tripConsumption = row
                }
                continue
            }
            val sid: String? = firstKnownSid(row.sids)
            if (sid == null) continue
            row.value = addRow(table, row.label)
            rowsBySid.put(sid, row)
            addField(sid, INTERVAL)
        }
    }

    private fun addRow(table: TableLayout, label: Int): TextView {
        val tableRow = TableRow(this)
        val padding = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 4f, resources.displayMetrics).toInt()
        tableRow.setPadding(0, padding, 0, padding)

        val labelView = TextView(this)
        labelView.setText(label)
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        tableRow.addView(labelView)

        val valueView = TextView(this)
        valueView.setText(string.default_Dash)
        valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        valueView.gravity = Gravity.END
        valueView.setPadding(padding * 4, 0, 0, 0)
        tableRow.addView(valueView)

        table.addView(tableRow)
        return valueView
    }

    override fun onFieldUpdateEvent(field: Field) {
        runOnUiThread(
            Runnable {
                val row = rowsBySid.get(field.sID)
                if (row == null || row.value == null) return@Runnable
                val value = field.getValue()

                if (field.sID == Sid.TripMeterB) tripDistance = value
                if (field.sID == Sid.TripEnergyB) tripEnergy = value

                if (Double.isNaN(value) || (field.sID == Sid.RangeEstimate && value >= 1023)) {
                    row.value?.setText(string.default_Dash) // 1023 = range not available
                } else {
                    val decimals = if (field.sID == Sid.RealOdometer || field.sID == Sid.EVC_Odometer) 0 else 1
                    val text = String.format(Locale.getDefault(), "%." + decimals + "f", value)
                    row.value?.text = if (row.withUnit) text + " " + field.getUnit() else text
                }
                updateTripConsumption()
            },
        )
    }

    private fun updateTripConsumption() {
        if (tripConsumption?.value == null) return
        if (!(tripDistance > 0) || !(tripEnergy > 0)) {
            tripConsumption?.value?.setText(string.default_Dash)
        } else if (MainActivity.milesMode) {
            // trip distance is already converted to miles
            tripConsumption?.value?.text = String.format(Locale.getDefault(), "%.1f mi/kWh", tripDistance / tripEnergy)
        } else {
            tripConsumption?.value?.text = String.format(Locale.getDefault(), "%.1f kWh/100 km", tripEnergy * 100 / tripDistance)
        }
    }

    companion object {
        private const val INTERVAL = 5000
        private const val OUTSIDE_TEMP_HVAC = "764.6143.110"

        private fun firstKnownSid(sids: Array<out String>): String? {
            for (sid in sids) {
                if (MainActivity.fields.getBySID(sid) != null) return sid
            }
            return null
        }
    }
}
