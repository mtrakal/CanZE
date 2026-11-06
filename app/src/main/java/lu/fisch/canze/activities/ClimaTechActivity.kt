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
import java.lang.Double
import java.util.Locale
import kotlin.Array
import kotlin.Int
import kotlin.String
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

// If you want to monitor changes, you must add a FieldListener to the fields.
// For the simple activity, the easiest way is to implement it in the actitviy itself.
class ClimaTechActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    private val cooling_Status: Array<String?>? = MainActivity.getStringList(R.array.list_CoolingStatus)
    private val conditioning_Status: Array<String?>? = MainActivity.getStringList(
        if (MainActivity.isPh2) {
            R.array.list_ConditioningStatusPh2
        } else {
            R.array.list_ConditioningStatus
        },
    )
    private val climate_Status: Array<String?>? = MainActivity.getStringList(
        if (MainActivity.isPh2) {
            R.array.list_ClimateStatusPh2
        } else {
            R.array.list_ClimateStatus
        },
    )
    private val ptc_Relay: Array<String?>? = MainActivity.getStringList(R.array.list_PtcRelay)

    private val springViews: MutableMap<String?, Int?> = HashMap<String?, Int?>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(if (MainActivity.isSpring) R.layout.activity_climatech_spring else R.layout.activity_climatech)
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        if (MainActivity.isSpring) {
            initSpringListeners()
            return
        }
        // if (MainActivity.isZOE()) {
        addField(Sid.EngineFanSpeed, 0)
        // addListener(Sid.ChargingPower);
        addField(Sid.HvCoolingState, 0)
        addField(Sid.HvEvaporationTemp, 10000)
        addField(Sid.Pressure, 1000)
        addField(Sid.BatteryConditioningMode, 0)
        addField(Sid.ClimaLoopMode, 0)

        // addField(Sid.PtcRelay1, 1000);
        // addField(Sid.PtcRelay2, 1000);
        // addField(Sid.PtcRelay3, 1000);
        // }
        val tv = findViewById<TextView>(R.id.textLabel_climatePower)
        if (MainActivity.isPh2) {
            addField(Sid.ThermalComfortPower, 0)
            tv.text = resources.getString(string.label_ThermalComfortPower)
        } else {
            addField(Sid.DcPowerOut, 0)
            tv.text = resources.getString(string.label_DcPwr)
        }
    }

    private fun initSpringListeners() {
        springViews.clear()
        springViews.put(Sid.DcPowerOut, R.id.text_ClimatePower)
        springViews.put(Sid.ClimBlowerSpeed, R.id.text_ClimBlowerSpeed)
        springViews.put(Sid.ClimACConsumption, R.id.text_ClimACConsumption)
        springViews.put(Sid.ClimACCompressorState, R.id.text_ClimACCompressorState)
        springViews.put(Sid.ClimACCompressorAuth, R.id.text_ClimACCompressorAuth)
        springViews.put(Sid.ClimACCompressorRPM, R.id.text_ClimACCompressorRPM)
        springViews.put(Sid.ClimACCompressorVoltage, R.id.text_ClimACCompressorVoltage)
        springViews.put(Sid.ClimACCompressorTemp, R.id.text_ClimACCompressorTemp)
        springViews.put(Sid.ClimACCompressorError, R.id.text_ClimACCompressorError)
        springViews.put(Sid.ClimACCompressorInterlock, R.id.text_ClimACCompressorInterlock)
        springViews.put(Sid.FreonPressure, R.id.text_FreonPressure)
        springViews.put(Sid.BCBWaterTemp, R.id.text_BCBWaterTemp)
        springViews.put(Sid.BCBInternalTemp, R.id.text_BCBInternalTemp)
        springViews.put(Sid.HeatWaterTemp, R.id.text_HeatWaterTemp)
        springViews.put(SPRING_SETPOINT, R.id.text_ClimSetpoint)
        springViews.put(Sid.FanCabinStatus, R.id.text_FanCabinStatus)
        springViews.put(Sid.ETSState, R.id.text_ETSState)
        springViews.put(Sid.FanActivation, R.id.text_FanActivation)
        springViews.put(Sid.EngineFanSpeedCounter, R.id.text_EngineFanSpeedCounter)
        for (sid in springViews.keys) {
            addField(sid, 2000)
        }
    }

    private fun showSpringField(field: Field) {
        val viewId = springViews.get(field.sID)
        if (viewId == null) return
        val tv = findViewById<TextView?>(viewId)
        if (tv == null) return
        val value = field.getValue()
        if (Double.isNaN(value)) {
            tv.setText(string.default_Dash)
        } else if (field.isList()) {
            // list entries look like "1:Enable"
            val text = field.listValue ?: ""
            val colon = text.indexOf(':')
            tv.text = if (colon >= 0) text.substring(colon + 1) else text
        } else {
            tv.text = String.format(Locale.getDefault(), "%." + field.decimals + "f", value)
        }
    }

    // This is the event fired as soon as this the registered fields are
    // getting updated by the corresponding reader class.
    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                if (MainActivity.isSpring) {
                    showSpringField(field)
                    return
                }
                val fieldId = field.sID
                var tv: TextView? = null
                val value: Int

                // get the text field
                when (fieldId) {
                    Sid.EngineFanSpeed -> tv = findViewById<TextView?>(R.id.text_EFS)

                    Sid.DcPowerOut -> tv = findViewById<TextView?>(R.id.text_ClimatePower)

                    Sid.HvCoolingState -> {
                        value = field.getValue().toInt()
                        tv = findViewById<TextView?>(R.id.text_HCS)
                        if (tv != null && cooling_Status != null && value >= 0 && value < cooling_Status.size) tv.setText(cooling_Status[value])
                        tv = null
                    }

                    Sid.HvEvaporationTemp -> tv = findViewById<TextView?>(R.id.text_HET)

                    Sid.Pressure -> tv = findViewById<TextView?>(R.id.text_PRE)

                    Sid.BatteryConditioningMode -> {
                        value = field.getValue().toInt()
                        tv = findViewById<TextView?>(R.id.text_HCM)
                        if (tv != null && conditioning_Status != null && value >= 0 && value < conditioning_Status.size) tv.setText(conditioning_Status[value])
                        tv = null
                    }

                    Sid.ClimaLoopMode -> {
                        value = field.getValue().toInt()
                        tv = findViewById<TextView?>(R.id.text_CLM)
                        if (tv != null && climate_Status != null && value >= 0 && value < climate_Status.size) tv.setText(climate_Status[value])
                        tv = null
                    }

                    Sid.ThermalComfortPower -> tv = findViewById<TextView?>(R.id.text_ClimatePower)
                }
                // set regular new content, all exeptions handled above
                if (tv != null) {
                    tv.text = String.format(Locale.getDefault(), "%.1f", field.getValue())
                }

                // tv = (TextView) findViewById(R.id.textDebug);
                // tv.setText(fieldId);
            }
        })
    }

    companion object {
        // Dacia Spring: field -> text view. Status fields carry their value list in the CSV.
        private const val SPRING_SETPOINT = "800.6105.24"
    }
}
