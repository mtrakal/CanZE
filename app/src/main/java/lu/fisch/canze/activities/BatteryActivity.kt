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
import android.text.Html
import android.text.method.LinkMovementMethod
import android.widget.TextView
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener

class BatteryActivity :
    CanzeActivity(),
    DebugListener {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(if (MainActivity.isSpring) R.layout.activity_battery_spring else R.layout.activity_battery)

        val textView = findViewById<TextView>(R.id.link)
        textView.text = Html.fromHtml(MainActivity.getStringSingle(string.help_QA))
        textView.movementMethod = LinkMovementMethod.getInstance()
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        addField(Sid.BatterySerial, 60000)
    }

    /** */
    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                val tv: TextView?

                when (field.sID) {
                    Sid.BatterySerial -> {
                        tv = findViewById<TextView?>(R.id.textBatterySerial)
                        if (tv == null) return
                        if (MainActivity.isSpring) {
                            // the Spring LBC gives no serial, the Spring field definitions read the VIN instead
                            tv.setText(field.stringValue)
                        } else {
                            tv.text = String.format(Locale.getDefault(), "Serial: %X", field.getValue().toLong()).replace(" 26", "F")
                        }
                    }
                }
                // set regular new content, all exceptions handled above
                /*              if (tv != null) {
                    double val = field.getValue();
                    tv.setText(Double.isNaN(val) ? "" : String.format(Locale.getDefault(), "%.1f", val));
                } */
            }
        })
    }
}
