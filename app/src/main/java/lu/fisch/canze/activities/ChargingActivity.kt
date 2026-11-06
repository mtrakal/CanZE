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

// If you want to monitor changes, you must add a FieldField to the fields.
// For the simple activity, the easiest way is to implement it in the activity itself.
class ChargingActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    private var avChPwr = 0.0

    @ColorInt
    private var baseColor = 0

    @ColorInt
    private var alarmColor = 0
    private var dark = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_charging)

        val typedValue = TypedValue()
        val theme = this.theme
        theme.resolveAttribute(R.attr.colorButtonNormal, typedValue, true)
        baseColor = typedValue.data
        dark = ((baseColor and 0xff0000) <= 0xa00000)
        alarmColor = if (dark) baseColor + 0x200000 else baseColor - 0x00002020
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        if (MainActivity.isPh2) addField("7ec.5003.0", 2000) // open EVC

        addField(Sid.MaxCharge, 5000)
        addField(Sid.UserSoC, 5000)
        addField(Sid.RealSoC, 5000)
        addField(Sid.SOH, 5000) // state of health gives continuous timeouts. This frame is send at a very low rate
        addField(Sid.RangeEstimate, 5000)
        addField(Sid.DcPowerIn, 5000)
        addField(Sid.AvailableChargingPower, 5000)
        addField(Sid.HvTemp, 5000)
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

                // get the text field
                when (fieldId) {
                    Sid.MaxCharge -> {
                        val maxCharge = field.getValue()
                        tv = findViewById<TextView?>(R.id.text_max_charge)
                        tv?.setBackgroundColor(if (maxCharge < (avChPwr * 0.8) && avChPwr < 45.0) alarmColor else baseColor)
                    }

                    Sid.UserSoC -> tv = findViewById<TextView?>(R.id.textUserSOC)

                    Sid.RealSoC -> tv = findViewById<TextView?>(R.id.textRealSOC)

                    Sid.HvTemp -> tv = findViewById<TextView?>(R.id.textHvTemp)

                    Sid.SOH -> tv = findViewById<TextView?>(R.id.textSOH)

                    Sid.RangeEstimate -> {
                        tv = findViewById<TextView?>(R.id.textKMA)
                        if (field.getValue() >= 1023) {
                            tv?.text = "---"
                        } else {
                            tv?.text = String.format(Locale.getDefault(), "%.0f", field.getValue())
                        }
                        tv = null
                    }

                    Sid.DcPowerIn -> tv = findViewById<TextView?>(R.id.textDcPwr)

                    Sid.AvailableChargingPower -> {
                        avChPwr = field.getValue()
                        tv = findViewById<TextView?>(R.id.textAvChPwr)
                        if (avChPwr > 45.0) {
                            tv?.text = "---"
                            tv = null
                        }
                    }
                }
                // set regular new content, all exceptions handled above
                if (tv != null) {
                    tv.text = String.format(Locale.getDefault(), "%.1f", field.getValue())
                }
            }
        })
    }
}
