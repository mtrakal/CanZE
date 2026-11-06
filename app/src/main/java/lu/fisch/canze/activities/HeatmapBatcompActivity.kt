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
class HeatmapBatcompActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    private var mean = 0.0
    private val lastVal = doubleArrayOf(0.0, 15.0, 15.0, 15.0, 15.0, 15.0, 15.0, 15.0, 15.0, 15.0, 15.0, 15.0, 15.0)
    private val lastCell = 12 // 4;

    @ColorInt
    private var baseColor = 0
    private var dark = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // setContentView(MainActivity.isZOE() ? R.layout.activity_heatmap_batcomp : R.layout.activity_heatmap_batcomp2);
        setContentView(R.layout.activity_heatmap_batcomp)

        val typedValue = TypedValue()
        val theme = this.theme
        theme.resolveAttribute(R.attr.colorButtonNormal, typedValue, true)
        baseColor = typedValue.data
        dark = ((baseColor and 0xff0000) <= 0xa00000)
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        // if(MainActivity.isZOE()) {
        //    lastCell = 12;
        // }
        for (i in 1..lastCell) {
            val sid = Sid.Preamble_CompartmentTemperatures + (8 + i * 24) // remember, first is pos 32, i starts s at 1
            addField(sid, 5000)
        }
    }

    // This is the event fired as soon as this the registered fields are
    // getting updated by the corresponding reader class.
    override fun onFieldUpdateEvent(field: Field) {
        val fieldId = field.sID

        // get the text field
        if (fieldId.startsWith(Sid.Preamble_CompartmentTemperatures)) {
            val cell = (fieldId.split("[.]".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()[2].toInt() - 8) / 24 // cell is 1-based
            val value = field.getValue()
            lastVal[cell] = value
            // calculate the mean value of the previous full round
            if (cell == lastCell) {
                mean = 0.0
                for (i in 1..lastCell) {
                    mean += lastVal[i]
                }
                mean /= lastCell.toDouble()

                // the update has to be done in a separate thread
                // otherwise the UI will not be repainted doing that here only when the entire temperature array is (supposed to be) in,
                runOnUiThread(object : Runnable {
                    override fun run() {
                        for (i in 1..lastCell) {
                            val tv = findViewById<TextView?>(resources.getIdentifier("text_comp_" + i + "_temp", "id", packageName))
                            if (tv != null) {
                                // tv.setText("" + lastVal[i]);
                                tv.text = String.format(Locale.getDefault(), "%.0f", lastVal[i])
                                val delta = (50 * (lastVal[i] - mean)).toInt() // color is temp minus mean
                                tv.setBackgroundColor(makeColor(delta))
                            }
                        }
                    }
                })
            }
        }
    }

    @ColorInt
    private fun makeColor(delta: Int): Int {
        var delta = delta

        @ColorInt val color = baseColor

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
