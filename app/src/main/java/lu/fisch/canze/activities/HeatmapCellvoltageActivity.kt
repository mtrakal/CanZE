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

import android.graphics.Paint
import android.os.Bundle
import android.util.TypedValue
import android.widget.TextView
import androidx.annotation.ColorInt
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

/**
 * Heatmap by jeroen on 27-10-15.
 */
class HeatmapCellvoltageActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    private var mean = 0.0
    private var lowest = 0.0
    private var highest = 0.0
    private var cutoff = 0.0
    private val lastVoltage = doubleArrayOf(
        0.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
        4.0,
    )
    private val balancingBits = BooleanArray(97)

    // Dacia Spring has 72 cells (12 modules of 6), the ZOE 96 (12 modules of 8)
    private val lastCell = if (MainActivity.isSpring) 72 else 96

    @ColorInt
    private var baseColor = 0
    private var dark = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(if (MainActivity.isSpring) R.layout.activity_heatmap_cellvoltage_spring else R.layout.activity_heatmap_cellvoltage)

        val typedValue = TypedValue()
        val theme = this.theme
        theme.resolveAttribute(R.attr.colorButtonNormal, typedValue, true)
        baseColor = typedValue.data
        dark = ((baseColor and 0xff0000) <= 0xa00000)
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        // Battery compartment temperatures
        for (i in 1..62) {
            val sid = Sid.Preamble_CellVoltages1 + (i * 16) // remember, first is pos 16, i starts at 1
            addField(sid)
        }
        for (i in 63..lastCell) {
            val sid = Sid.Preamble_CellVoltages2 + ((i - 62) * 16) // remember, first is pos 16, i starts at 1
            addField(sid)
        }
        // the Spring LBC has no per-cell balancing bytes in the same layout
        var i = 0
        while (i < 12 && !MainActivity.isSpring) {
            val sid = Sid.Preamble_BalancingBytes + ((i + 2) * 8) // remember, first is pos 16, i starts at 0
            addField(sid)
            i++
        }
    }

    // This is the event fired as soon as this the registered fields are
    // getting updated by the corresponding reader class.
    override fun onFieldUpdateEvent(field: Field) {
        // get the text field
        val fieldId = field.sID
        var cell = 0
        if (fieldId.startsWith(Sid.Preamble_CellVoltages1)) {
            cell = (fieldId.split("[.]".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()[2].toInt()) / 16 // cell is 1-based
        } else if (fieldId.startsWith(Sid.Preamble_CellVoltages2)) {
            cell = (fieldId.split("[.]".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()[2].toInt()) / 16 + 62 // cell is 1-based
        } else if (fieldId.startsWith(Sid.Preamble_BalancingBytes)) {
            cell = (fieldId.split("[.]".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()[2].toInt()) / 8 - 2 // cell is 0-based
            var mask = 128
            val value = field.getValue().toInt()
            for (i in 0..7) {
                balancingBits[cell * 8 + i + 1] = ((value and mask) != 0)
                mask = mask shr 1
            }
            return
        }
        if (cell > 0 && cell <= lastCell) {
            val value = field.getValue()

            lastVoltage[cell] = value
            if (cell == lastCell) {
                mean = 0.0
                lowest = 5.0
                highest = 3.0
                // lastVoltage[20] = 3.5; fake for test
                for (i in 1..lastCell) {
                    mean += lastVoltage[i]
                    if (lastVoltage[i] < lowest) lowest = lastVoltage[i]
                    if (lastVoltage[i] > highest) highest = lastVoltage[i]
                }
                mean /= lastCell.toDouble()
                cutoff = if (lowest < 3.712) mean - (highest - mean) * 1.5 else 2.0

                // the update has to be done in a separate thread
                // otherwise the UI will not be repainted
                runOnUiThread(object : Runnable {
                    override fun run() {
                        for (i in 1..lastCell) {
                            val tv = findViewById<TextView?>(resources.getIdentifier("text_cell_" + i + "_voltage", "id", packageName))
                            if (tv != null) {
                                // tv.setText(String.format("%.3f", lastVoltage[i]));
                                if (balancingBits[i]) {
                                    tv.paintFlags = tv.paintFlags or Paint.UNDERLINE_TEXT_FLAG
                                } else {
                                    tv.paintFlags = tv.paintFlags and (Paint.UNDERLINE_TEXT_FLAG.inv())
                                }
                                tv.text = String.format(Locale.getDefault(), "%.3f", lastVoltage[i])
                                val delta = (5000 * (lastVoltage[i] - mean)).toInt() // color is temp minus mean. 1mV difference is 5 color ticks
                                tv.setBackgroundColor(makeColor(delta))
                            }
                        }

                        // Only update the high-low if we have realistic data
                        if (highest >= lowest) {
                            var tv = findViewById<TextView?>(R.id.text_CellVoltageTop)
                            if (tv != null) {
                                tv.text = String.format("%.3f", highest)
                            }
                            tv = findViewById<TextView?>(R.id.text_CellVoltageBottom)
                            if (tv != null) {
                                tv.text = String.format("%.3f", lowest)
                            }
                            tv = findViewById<TextView?>(R.id.text_CellVoltageDelta)
                            if (tv != null) {
                                tv.text = String.format("%d", Math.round(1000 * (highest - lowest)))
                            }
                        }
                    }
                })
            }
            return
        }
    }

    @ColorInt
    private fun makeColor(delta: Int): Int {
        var delta = delta
        if (delta > 62) {
            delta = 62
        } else if (delta < -62) {
            delta = -62
        }
        if (dark) {
            if (delta > 0) {
                return baseColor + (delta * 0x010000) // one tick is one red
            } else {
                return baseColor - (delta * 0x000001) // one degree below is a 16th blue added
            }
        } else { // light
            if (delta > 0) {
                return baseColor - (delta * 0x000101) // one tick is one red
            } else {
                return baseColor + (delta * 0x010100) // one degree below is a 16th blue added
            }
        }
    }
}
