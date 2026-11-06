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
import android.view.View
import android.widget.TableLayout
import android.widget.TextView
import java.lang.Double
import java.util.Locale
import kotlin.Array
import kotlin.Int
import kotlin.String
import lu.fisch.canze.R
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.devices.Device
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

class ChargingTechActivity : CanzeActivity(), FieldListener, DebugListener {
    private val plug_Status: Array<String?>? = MainActivity.getStringList(R.array.list_PlugStatus)
    private val mains_Current_Type: Array<String?>? = MainActivity.getStringList(R.array.list_MainsCurrentType)
    private val supervisor_State: Array<String?>? = MainActivity.getStringList(
        if (MainActivity.isPh2)
            R.array.list_SupervisorStatePh2
        else
            R.array.list_SupervisorState
    )
    private val completion_Status: Array<String?>? = MainActivity.getStringList(R.array.list_CompletionStatus)
    private val evse_status: Array<String?>? = MainActivity.getStringList(R.array.list_EVSEStatus)
    private val evse_failure_status: Array<String?>? = MainActivity.getStringList(R.array.list_EVSEFailureStatus)
    private val ev_ready_status: Array<String?>? = MainActivity.getStringList(R.array.list_EVReady)
    private val cplc_com_status: Array<String?>? = MainActivity.getStringList(R.array.list_CPLCComStatus)
    private val ev_request_state: Array<String?>? = MainActivity.getStringList(R.array.list_EVRequestState)
    private val evse_state: Array<String?>? = MainActivity.getStringList(R.array.list_EVSEState)
    private val limit_reached: Array<String?>? = MainActivity.getStringList(R.array.list_EVSELimitReached)

    private var dcVolt = 0.0 // holds the DC voltage, so we can calculate the power when the amps come in
    private var pilot = 0.0
    private var usoc = 0.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chargingtech)
        if (MainActivity.isPh2) {
            val tl: TableLayout
            tl = findViewById<TableLayout>(R.id.tableLayoutEVSE)
            tl.setVisibility(View.VISIBLE)
        }
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        addField(Sid.BcbTesterInit, Device.INTERVAL_ONCE)
        addField(Sid.MaxCharge, 5000)
        addField(Sid.ACPilot, 5000)
        addField(Sid.PlugConnected, 5000)
        addField(Sid.UserSoC, 5000)
        addField(Sid.RealSoC, 5000)
        addField(Sid.AvailableChargingPower, 5000)
        addField(Sid.AvailableEnergy, 5000)
        addField(Sid.SOH, 5000) // state of health gives continuous timeouts. This frame is send at a very low rate
        addField(Sid.RangeEstimate, 5000)
        addField(Sid.HvKilometers, 5000)
        addField(Sid.TractionBatteryVoltage, 5000)
        addField(Sid.TractionBatteryCurrent, 5000)

        // Battery compartment temperatures
        val lastCell = 12
        for (i in 0..<lastCell) {
            var sid = Sid.Preamble_CompartmentTemperatures + (32 + i * 24)
            addField(sid, 5000)
            sid = Sid.Preamble_BalancingBytes + (16 + i * 8)
            addField(sid, 5000)
        }

        addField(Sid.BcbTesterAwake, 1500)
        addField(Sid.MainsCurrentType)
        addField(Sid.Phase1currentRMS)
        addField(Sid.Phase2CurrentRMS)
        addField(Sid.Phase3CurrentRMS)
        if (!MainActivity.isPh2 && !MainActivity.isSpring) {
            addField(Sid.PhaseVoltage1)
            addField(Sid.PhaseVoltage2)
            addField(Sid.PhaseVoltage3)
        }
        if (!MainActivity.isSpring) { // the Spring charger reports no phase voltages
            addField(Sid.InterPhaseVoltage12)
            addField(Sid.InterPhaseVoltage23)
            addField(Sid.InterPhaseVoltage31)
        }
        addField(Sid.MainsActivePower)
        addField(Sid.GroundResistance)
        addField(Sid.SupervisorState)
        addField(Sid.CompletionStatus)

        // TODO: Add variable holding information if CCS charging is available for the car
        if (MainActivity.isPh2) {
            addField(Sid.CCSEVSEStatus)
            addField(Sid.CCSFailureStatus)
            addField(Sid.CCSEVReady)
            addField(Sid.CCSCPLCComStatus)
            addField(Sid.CCSEVRequestState)
            addField(Sid.CCSEVSEState)
            addField(Sid.CCSEVSEMaxPower)
            addField(Sid.CCSEVSEPowerLimitReached)
            addField(Sid.CCSEVSEMaxVoltage)
            addField(Sid.CCSEVSEPresentVoltage)
            addField(Sid.CCSEVSEVoltageLimitReaced)
            addField(Sid.CCSEVSEMaxCurrent)
            addField(Sid.CCSEVSEPresentCurrent)
            addField(Sid.CCSEVSECurrentLimitReached)
        }

        if (MainActivity.altFieldsMode) {
            addField(Sid.BcbVersion) // pre 0x0800 versions have a pilot PWM resolution of 1
        }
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
                val value: Int

                // get the text field
                when (fieldId) {
                    Sid.MaxCharge -> tv = findViewById<TextView?>(R.id.text_max_charge)
                    Sid.ACPilot -> {
                        pilot = field.getValue() // save pilot amps
                        tv = findViewById<TextView?>(R.id.text_max_pilot)
                        tv?.setText(String.format(Locale.getDefault(), "%.0f", field.getValue()))
                        tv = null
                    }

                    Sid.UserSoC -> {
                        usoc = field.getValue() / 100.0
                        tv = findViewById<TextView?>(R.id.textUserSOC)
                    }

                    Sid.RealSoC -> tv = findViewById<TextView?>(R.id.textRealSOC)
                    Sid.SOH -> {
                        tv = findViewById<TextView?>(R.id.textSOH)
                        tv?.setText(String.format(Locale.getDefault(), "%.0f", field.getValue()))
                        tv = null
                    }

                    Sid.RangeEstimate -> {
                        tv = findViewById<TextView?>(R.id.textKMA)
                        if (field.getValue() >= 1023) {
                            tv?.setText("---")
                        } else {
                            tv?.setText(String.format(Locale.getDefault(), "%.0f", field.getValue()))
                        }
                        tv = null
                    }

                    Sid.TractionBatteryVoltage -> {
                        // save DC voltage for DC power purposes
                        dcVolt = field.getValue()
                        // continue
                        tv = findViewById<TextView?>(R.id.textVolt)
                    }

                    Sid.TractionBatteryCurrent -> {
                        // calculate DC power
                        val dcPwr = dcVolt * field.getValue() / 1000.0
                        tv = findViewById<TextView?>(R.id.textDcPwr)
                        tv?.setText(String.format(Locale.getDefault(), "%.1f", dcPwr))
                        // continue
                        tv = findViewById<TextView?>(R.id.textAmps)
                    }

                    Sid.AvailableChargingPower -> {
                        val avChPwr = field.getValue()
                        tv = findViewById<TextView?>(R.id.textAvChPwr)
                        if (avChPwr > 45.0) {
                            tv?.setText("-")
                            tv = null
                        }
                    }

                    Sid.AvailableEnergy -> {
                        if (usoc > 0) {
                            tv = findViewById<TextView?>(R.id.textETF)
                            tv?.setText(String.format(Locale.getDefault(), "%.1f", field.getValue() * (1 - usoc) / usoc))
                        }
                        tv = findViewById<TextView?>(R.id.textAvEner)
                    }

                    Sid.HvKilometers -> {
                        tv = findViewById<TextView?>(R.id.textHKM)
                        tv?.setText(String.format(Locale.getDefault(), "%.0f", field.getValue()))
                        tv = null
                    }

                    Sid.PlugConnected -> {
                        value = field.getValue().toInt()
                        tv = findViewById<TextView?>(R.id.textPlug)
                        if (tv != null && plug_Status != null && value >= 0 && value < plug_Status.size) tv.setText(plug_Status[value])
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "32" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_1_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "56" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_2_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "80" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_3_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "104" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_4_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "128" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_5_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "152" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_6_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "176" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_7_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "200" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_8_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "224" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_9_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "248" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_10_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "272" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_11_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_CompartmentTemperatures + "296" -> {
                        tv = findViewById<TextView?>(R.id.text_comp_12_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatTemperature, field.getValue()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "16" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_1_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "24" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_2_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "32" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_3_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "40" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_4_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "48" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_5_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "56" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_6_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "64" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_7_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "72" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_8_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "80" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_9_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "88" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_10_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "96" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_11_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.Preamble_BalancingBytes + "104" -> {
                        tv = findViewById<TextView?>(R.id.text_bala_12_temp)
                        tv?.setText(String.format(Locale.getDefault(), DefaultFormatBalancing, field.getValue().toInt()))
                        tv = null
                    }

                    Sid.MainsCurrentType -> {
                        tv = findViewById<TextView?>(R.id.textMainsCurrentType)
                        value = field.getValue().toInt()
                        if (tv != null && mains_Current_Type != null && value >= 0 && value < mains_Current_Type.size) tv.setText(mains_Current_Type[value])
                        tv = null
                    }

                    Sid.Phase1currentRMS -> tv = findViewById<TextView?>(R.id.textPhase1CurrentRMS)
                    Sid.Phase2CurrentRMS -> tv = findViewById<TextView?>(R.id.textPhase2CurrentRMS)
                    Sid.Phase3CurrentRMS -> tv = findViewById<TextView?>(R.id.textPhase3CurrentRMS)
                    Sid.PhaseVoltage1 -> tv = findViewById<TextView?>(R.id.textPhaseVoltage1)
                    Sid.PhaseVoltage2 -> tv = findViewById<TextView?>(R.id.textPhaseVoltage2)
                    Sid.PhaseVoltage3 -> tv = findViewById<TextView?>(R.id.textPhaseVoltage3)
                    Sid.InterPhaseVoltage12 -> tv = findViewById<TextView?>(R.id.textInterPhaseVoltage12)
                    Sid.InterPhaseVoltage23 -> tv = findViewById<TextView?>(R.id.textInterPhaseVoltage23)
                    Sid.InterPhaseVoltage31 -> tv = findViewById<TextView?>(R.id.textInterPhaseVoltage31)
                    Sid.MainsActivePower -> tv = findViewById<TextView?>(R.id.textMainsActivePower)
                    Sid.GroundResistance -> tv = findViewById<TextView?>(R.id.textGroundResistance)
                    Sid.SupervisorState -> {
                        tv = findViewById<TextView?>(R.id.textSupervisorState)
                        value = field.getValue().toInt()
                        if (tv != null && supervisor_State != null && value >= 0 && value < supervisor_State.size) tv.setText(supervisor_State[value])
                        tv = null
                    }

                    Sid.CompletionStatus -> {
                        tv = findViewById<TextView?>(R.id.textCompletionStatus)
                        value = field.getValue().toInt()
                        if (tv != null && completion_Status != null && value >= 0 && value < completion_Status.size) tv.setText(completion_Status[value])
                        tv = null
                    }

                    Sid.CCSEVSEStatus -> {
                        tv = findViewById<TextView?>(R.id.textEVSEStatus)
                        value = field.getValue().toInt()
                        if (tv != null && evse_status != null && value >= 0 && value < evse_status.size) tv.setText(evse_status[value])
                        tv = null
                    }

                    Sid.CCSFailureStatus -> {
                        tv = findViewById<TextView?>(R.id.textEVSEFailureStatus)
                        value = field.getValue().toInt()
                        if (tv != null && evse_failure_status != null && value >= 0 && value < evse_failure_status.size) tv.setText(evse_failure_status[value])
                        tv = null
                    }

                    Sid.CCSEVReady -> {
                        tv = findViewById<TextView?>(R.id.textEVReady)
                        value = field.getValue().toInt()
                        if (tv != null && ev_ready_status != null && value >= 0 && value < ev_ready_status.size) tv.setText(ev_ready_status[value])
                        tv = null
                    }

                    Sid.CCSCPLCComStatus -> {
                        tv = findViewById<TextView?>(R.id.textCPLCComStatus)
                        value = field.getValue().toInt()
                        if (tv != null && cplc_com_status != null && value >= 0 && value < cplc_com_status.size) tv.setText(cplc_com_status[value])
                        tv = null
                    }

                    Sid.CCSEVRequestState -> {
                        tv = findViewById<TextView?>(R.id.textEVRequestState)
                        value = field.getValue().toInt()
                        if (tv != null && ev_request_state != null && value >= 0 && value < ev_request_state.size) tv.setText(ev_request_state[value])
                        tv = null
                    }

                    Sid.CCSEVSEState -> {
                        tv = findViewById<TextView?>(R.id.textEVSEState)
                        value = field.getValue().toInt()
                        if (tv != null && evse_state != null && value >= 0 && value < evse_state.size) tv.setText(evse_state[value])
                        tv = null
                    }

                    Sid.CCSEVSEMaxPower -> tv = findViewById<TextView?>(R.id.textEVSEMaxPower)
                    Sid.CCSEVSEPowerLimitReached -> {
                        tv = findViewById<TextView?>(R.id.textEVSEPowerLimitReached)
                        value = field.getValue().toInt()
                        if (tv != null && limit_reached != null && value >= 0 && value < limit_reached.size) tv.setText(limit_reached[value])
                        tv = null
                    }

                    Sid.CCSEVSEMaxVoltage -> tv = findViewById<TextView?>(R.id.textEVSEMaxVoltage)
                    Sid.CCSEVSEPresentVoltage -> tv = findViewById<TextView?>(R.id.textEVSEPresentVoltage)
                    Sid.CCSEVSEVoltageLimitReaced -> {
                        tv = findViewById<TextView?>(R.id.textEVSEVoltageLimitReached)
                        value = field.getValue().toInt()
                        if (tv != null && limit_reached != null && value >= 0 && value < limit_reached.size) tv.setText(limit_reached[value])
                        tv = null
                    }

                    Sid.CCSEVSEMaxCurrent -> tv = findViewById<TextView?>(R.id.textEVSEMaxCurrent)
                    Sid.CCSEVSEPresentCurrent -> tv = findViewById<TextView?>(R.id.textEVSEPresentCurrent)
                    Sid.CCSEVSECurrentLimitReached -> {
                        tv = findViewById<TextView?>(R.id.textEVSECurrentLimitReached)
                        value = field.getValue().toInt()
                        if (tv != null && limit_reached != null && value >= 0 && value < limit_reached.size) tv.setText(limit_reached[value])
                        tv = null
                    }

                    Sid.BcbVersion -> {
                        val bcbVersionField = Fields.instance.getBySID(Sid.ACPilotDutyCycle)
                        if (bcbVersionField != null) bcbVersionField.resolution = if (field.getValue().toInt() < 0x0800) 1.0 else 0.5
                    }
                }
                // set regular new content, all exceptions handled above
                if (tv != null) {
                    val `val` = field.getValue()
                    tv.setText(if (Double.isNaN(`val`)) "" else String.format(Locale.getDefault(), "%.1f", `val`))
                }
            }
        })
    }

    companion object {
        // Bcbtesterinit and -awake are hardcoded here, but shoud of course be optionally taken from
        // the ECU getSessionRequired and getStartDiag. However, since the BCB fields are aliassed in
        // Ph2 to the 11 bits address, we leave it like this for now
        /* Todo
         Add unaliased settings for BCB tester fields in _FieldsPh2, and make tester logic here
         use the formal ECU settings
     */
        const val DefaultFormatTemperature: String = "%3.0f"
        const val DefaultFormatBalancing: String = "%02X"
    }
}
