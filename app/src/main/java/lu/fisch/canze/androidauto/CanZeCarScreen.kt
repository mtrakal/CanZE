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
package lu.fisch.canze.androidauto

import android.os.Handler
import android.os.Looper
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import java.util.Locale
import kotlin.Any
import kotlin.Array
import kotlin.Boolean
import kotlin.Exception
import kotlin.Int
import kotlin.String
import kotlin.Suppress
import kotlin.arrayOf
import kotlin.concurrent.Volatile
import lu.fisch.canze.R
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.VirtualField
import lu.fisch.canze.androidauto.AaDemoManager.DemoDataListener
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.logging.AppLog

/**
 * Main Android Auto screen for CanZE.
 * Displays key vehicle information on the Android Auto display.
 * 
 * The fields are registered with the device as application fields (so they are polled whatever
 * screen the phone shows) and read once a second on the main thread. Reading instead of listening
 * survives MainActivity replacing the device and the field objects (every loadSettings).
 */
class CanZeCarScreen(carContext: CarContext) : Screen(carContext), DemoDataListener {
    // Dynamic field values map - stores the SID values received so far (main thread only)
    private val fieldValues: MutableMap<String?, Double?> = HashMap<String?, Double?>()

    // the fields registered with registeredDevice, by SID
    private val registeredFields: MutableMap<String?, Field> = HashMap<String?, Field>()
    private var registeredDevice: Device? = null

    // True once at least one real field value has been received from the device
    private var hasRealData = false
    private var connected = false
    private var lastShown: String? = null

    // SIDs to monitor (default or from Custom page)
    private var activeSids: Array<String>? = null

    private val handler = Handler(Looper.getMainLooper())
    private val refresh: Runnable = object : Runnable {
        override fun run() {
            refreshValues()
            handler.postDelayed(this, REFRESH_INTERVAL.toLong())
        }
    }

    /**
     * Loads active SIDs based on user's Custom page selection.
     * If Custom page is empty, uses default SIDs.
     */
    private fun loadActiveSids() {
        try {
            val selectedIds = ActivityFieldMapper.selectedActivityIds
            activeSids = ActivityFieldMapper.getAggregatedSids(selectedIds)
        } catch (e: Exception) {
            AppLog.w("CanZeCarScreen: Error loading custom SIDs: " + e.message)
            activeSids = null
        }

        // If no custom selection or no mappings found, use default fields
        if (activeSids.isNullOrEmpty()) {
            activeSids = arrayOf<String>(
                Sid.UserSoC,
                Sid.RealSoC,
                Sid.RangeEstimate,
                Sid.DcPowerIn,
                Sid.HvTemp,
                Sid.RealSpeed,
                Sid.SOH
            )
        }

        // values are not known until they arrive: no defaults, missing ones are shown as "–"
    }

    override fun onGetTemplate(): Template {
        // a pane shows only about 4 rows in most cars, a list shows more
        val listBuilder = ItemList.Builder()
        val isDemoActive: Boolean = AaDemoManager.instance.isDemoActive

        // Show welcome screen until demo is active, the dongle is connected or data arrives
        if (!isDemoActive && !connected && !hasRealData) {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.aa_connection_status_title))
                    .addText(carContext.getString(R.string.aa_connection_status_disconnected))
                    .build()
            )
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.aa_connection_instructions_title))
                    .addText(carContext.getString(R.string.aa_connection_instructions_text))
                    .build()
            )
            return list(listBuilder, carContext.getString(R.string.app_name))
        }

        // Dynamically build rows based on active SIDs from Custom page
        if (activeSids != null) {
            for (sid in activeSids) {
                val row = buildRowForSid(sid)
                if (row != null) {
                    listBuilder.addItem(row)
                }
            }
        }

        val title = if (isDemoActive)
            carContext.getString(R.string.app_name) + " " + carContext.getString(R.string.aa_demo_badge)
        else
            carContext.getString(R.string.app_name)
        return list(listBuilder, title)
    }

    @Suppress("deprecation") // setTitle/setHeaderAction: Header needs car API level 7
    private fun list(listBuilder: ItemList.Builder, title: String): Template {
        return ListTemplate.Builder()
            .setSingleList(listBuilder.build())
            .setTitle(title)
            .setHeaderAction(Action.APP_ICON)
            .build()
    }

    /**
     * Builds a Row for display based on SID.
     * Returns null if SID is unknown or should not be displayed.
     */
    private fun buildRowForSid(sid: String): Row {
        var value = fieldValues.get(sid)
        if (value == null) {
            value = Double.NaN // not received yet, shown as "–"
        }

        when (sid) {
            Sid.UserSoC -> return row(R.string.aa_user_soc_title, R.string.aa_format_percent, value)
            Sid.RealSoC -> return row(R.string.aa_real_soc_title, R.string.aa_format_percent, value)
            Sid.SOH -> return row(R.string.aa_soh_title, R.string.aa_format_percent, value)

            Sid.RangeEstimate -> return row(R.string.aa_range_title, R.string.aa_format_km, value)
            Sid.AvailableEnergy -> return row(R.string.label_AvEner, R.string.aa_format_kwh, value)
            Sid.Total_kWh -> return row(R.string.label_TotKwh, R.string.aa_format_kwh0, value)
            Sid.Counter_Full -> return row(R.string.label_CountFull, R.string.aa_format_number, value)
            Sid.Counter_Partial -> return row(R.string.label_CountPartial, R.string.aa_format_number, value)

            Sid.RealSpeed -> return row(R.string.aa_speed_title, R.string.aa_format_kmh, value)
            Sid.TripMeterB -> return row(R.string.label_TripDistance, R.string.aa_format_km, value)
            Sid.TripEnergyB -> return row(R.string.label_TripEnergy, R.string.aa_format_kwh, value)
            Sid.EVC_Odometer -> return row(R.string.label_distance, R.string.aa_format_km, value)

            Sid.HvTemp -> return row(R.string.aa_hv_temp_title, R.string.aa_format_celsius, value)
            Sid.AverageBatteryTemperature -> return row(R.string.label_BatteryTemperature, R.string.aa_format_celsius, value)
            Sid.HvEvaporationTemp -> return row(R.string.label_HVEvaporationTemp, R.string.aa_format_celsius, value)

            Sid.DcPowerIn -> return row(R.string.aa_charging_power_title, R.string.aa_format_kw, value)
            Sid.DcPowerOut -> return row(R.string.label_DcPwr, R.string.aa_format_kw, value)
            Sid.TractionBatteryVoltage -> return row(R.string.label_Volt, R.string.aa_format_v1, value)
            Sid.TractionBatteryCurrent -> return row(R.string.label_Amps, R.string.aa_format_a, value)

            Sid.Instant_Consumption -> return row(R.string.label_InstantConsumption, R.string.aa_format_kwh100km, value)
            Sid.AverageConsumption -> return row(R.string.label_TripConsumption, R.string.aa_format_kwh100km, value)
            Sid.WorstAverageConsumption -> return row(R.string.label_kWh100km, R.string.aa_format_kwh100km, value)
            Sid.BestAverageConsumption -> return row(R.string.label_kWh100km, R.string.aa_format_kwh100km, value)

            Sid.TotalPositiveTorque -> return row(R.string.label_driver_torque_request, R.string.aa_format_nm, value)
            Sid.TotalNegativeTorque -> return row(R.string.label_WheelTorque, R.string.aa_format_nm, value)
            Sid.TotalPotentialResistiveWheelsTorque -> return row(R.string.label_WheelTorque, R.string.aa_format_nm, value)
            Sid.FrictionTorque -> return row(R.string.label_diff_friction_torque, R.string.aa_format_nm, value)
            Sid.ElecBrakeTorque -> return row(R.string.label_ElecBrakeWheelsTorqueApplied, R.string.aa_format_nm, value)

            Sid.MaxCharge -> return row(R.string.label_max_charge, R.string.aa_format_a, value)
            Sid.ACPilot -> return row(R.string.label_max_pilot, R.string.aa_format_a, value)
            Sid.AvailableChargingPower -> return row(R.string.label_AvChPwr, R.string.aa_format_kw, value)
            Sid.PlugConnected -> return rowText(
                R.string.label_Plug,
                if (value > 0) R.string.aa_plug_connected else R.string.aa_plug_disconnected
            )

            Sid.MainsActivePower -> return row(R.string.label_MainsActivePowerConsumed, R.string.aa_format_kw, value)
            Sid.Phase1currentRMS, Sid.Phase2CurrentRMS, Sid.Phase3CurrentRMS -> return row(R.string.label_phaseCurrent, R.string.aa_format_a, value)
            Sid.PhaseVoltage1, Sid.PhaseVoltage2, Sid.PhaseVoltage3 -> return row(R.string.label_PhaseVoltage, R.string.aa_format_v0, value)
            Sid.InterPhaseVoltage12, Sid.InterPhaseVoltage23, Sid.InterPhaseVoltage31 -> return row(R.string.label_InterPhaseVoltage, R.string.aa_format_v0, value)

            Sid.Aux12V -> return row(R.string.label_12V, R.string.aa_format_v2, value)
            Sid.Aux12A -> return row(R.string.label_12A, R.string.aa_format_a, value)
            Sid.DcLoad -> return row(R.string.label_DcLoad, R.string.aa_format_w, value)
            Sid.AuxStatus -> return row(R.string.label_AuxStatus, R.string.aa_format_number, value)
            Sid.VehicleState -> return row(R.string.label_vehiclestate, R.string.aa_format_number, value)
            Sid.VoltageUnderLoad -> return row(R.string.label_VoltageLoad, R.string.aa_format_v2, value)
            Sid.CurrentUnderLoad -> return row(R.string.label_CurrentLoad, R.string.aa_format_a, value)

            Sid.EngineFanSpeed -> return row(R.string.label_EngineFanSpeed, R.string.aa_format_percent, value)
            Sid.HvCoolingState -> return row(R.string.label_HVCoolingState, R.string.aa_format_number, value)
            Sid.Pressure -> return row(R.string.label_ACPressure, R.string.aa_format_bar, value)
            Sid.BatteryConditioningMode -> return row(R.string.label_HVBatConditioningMode, R.string.aa_format_number, value)
            Sid.ThermalComfortPower -> return row(R.string.label_ThermalComfortPower, R.string.aa_format_kw, value)

            Sid.TireFLPressure -> return row(R.string.label_TireFL, R.string.aa_format_kpa, value)
            Sid.TireFRPressure -> return row(R.string.label_TireFR, R.string.aa_format_kpa, value)
            Sid.TireRLPressure -> return row(R.string.label_TireRL, R.string.aa_format_kpa, value)
            Sid.TireRRPressure -> return row(R.string.label_TireRR, R.string.aa_format_kpa, value)
            Sid.TireFLState -> return row(R.string.label_TireFL, R.string.aa_format_number, value)
            Sid.TireFRState -> return row(R.string.label_TireFR, R.string.aa_format_number, value)
            Sid.TireRLState -> return row(R.string.label_TireRL, R.string.aa_format_number, value)
            Sid.TireRRState -> return row(R.string.label_TireRR, R.string.aa_format_number, value)

            Sid.HvKilometers -> return row(R.string.label_HKM, R.string.aa_format_km, value)
            Sid.BcbTesterAwake -> return rowText(
                R.string.label_ChaStatus,
                if (value > 0) R.string.aa_bcb_awake else R.string.aa_bcb_sleeping
            )

            else -> return Row.Builder()
                .setTitle("SID: " + sid)
                .addText(if (java.lang.Double.isNaN(value)) NO_VALUE else fmt("%.2f", value))
                .build()
        }
    }

    init {
        // Load custom fields from user's Custom page selection
        loadActiveSids()

        AaDemoManager.instance.addListener(this)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                startedScreens++
                handler.post(refresh)
            }

            override fun onStop(owner: LifecycleOwner) {
                startedScreens--
                handler.removeCallbacks(refresh)
            }

            override fun onDestroy(owner: LifecycleOwner) {
                AaDemoManager.instance.removeListener(this@CanZeCarScreen)
                unregisterFields()
            }
        })
    }

    /** Builds a Row using a label string resource and a format string resource with a double value.  */
    private fun row(titleRes: Int, formatRes: Int, value: Double): Row {
        return Row.Builder()
            .setTitle(carContext.getString(titleRes))
            .addText(
                if (java.lang.Double.isNaN(value))
                    NO_VALUE
                else String.format(Locale.getDefault(), carContext.getString(formatRes), value)
            )
            .build()
    }

    /** Builds a Row using two string resources (title + text, no formatting).  */
    private fun rowText(titleRes: Int, textRes: Int): Row {
        return Row.Builder()
            .setTitle(carContext.getString(titleRes))
            .addText(carContext.getString(textRes))
            .build()
    }

    private fun row(title: String, text: String): Row {
        return Row.Builder().setTitle(title).addText(text).build()
    }

    private fun fmt(format: String, vararg args: Any?): String {
        return String.format(Locale.getDefault(), format, *args)
    }

    /**
     * Registers the shown fields with the current device (again, when MainActivity replaced the
     * device or the fields), reads their values and redraws when something changed.
     */
    private fun refreshValues() {
        try {
            val device = MainActivity.device
            val fields = MainActivity.fields
            connected = device != null && device.isConnected
            if (device != null && fields != null && activeSids != null) {
                if (device !== registeredDevice) {
                    unregisterFields()
                    registeredDevice = device
                }
                val demo: Boolean = AaDemoManager.instance.isDemoActive
                for (sid in activeSids) {
                    val field = fields.getBySID(sid)
                    if (field == null) continue
                    if (registeredFields.get(sid) !== field) {
                        // also registers the real fields a virtual field is computed from
                        device.addApplicationField(field, FIELD_INTERVAL)
                        registeredFields.put(sid, field)
                    }
                    val value = field.getValue()
                    if (!demo && !java.lang.Double.isNaN(value)) {
                        fieldValues.put(sid, value)
                        hasRealData = true
                    }
                }
            }
        } catch (e: Exception) {
            AppLog.w("CanZeCarScreen: refresh failed: " + e.message)
        }
        invalidateIfChanged()
    }

    private fun unregisterFields() {
        val device = registeredDevice
        if (device != null) {
            for (field in registeredFields.values) {
                if (field is VirtualField) {
                    for (realField in field.fields) {
                        device.removeApplicationField(realField)
                    }
                } else {
                    device.removeApplicationField(field)
                }
            }
            // MainActivity's own application fields (speed for the safe driving mode) may have
            // been among them
            val mainActivity = MainActivity.getInstance()
            if (mainActivity != null) mainActivity.registerApplicationFields()
        }
        registeredFields.clear()
        registeredDevice = null
    }

    /**
     * Redraw only on a change: the host limits how often templates may be updated.
     */
    private fun invalidateIfChanged() {
        val shown = connected.toString() + " " + hasRealData + " " + AaDemoManager.instance.isDemoActive + " " + fieldValues
        if (shown != lastShown) {
            lastShown = shown
            invalidate()
        }
    }

    // --- AaDemoManager.DemoDataListener ---
    override fun onDemoDataUpdate(sid: String?, value: Double) {
        fieldValues.put(sid, value)
        invalidateIfChanged()
    }

    override fun onDemoStateChanged(active: Boolean) {
        if (!active) {
            // Demo stopped – forget the demo values, real ones are read again
            fieldValues.clear()
            hasRealData = false
        }
        invalidateIfChanged()
    }

    companion object {
        private const val REFRESH_INTERVAL = 1000

        // how often the device should query the fields shown in the car
        private const val FIELD_INTERVAL = 2000

        // number of started car screens: while > 0 the phone keeps the dongle connected in the background
        @Volatile
        private var startedScreens = 0

        @JvmStatic
        val isActive: Boolean
            /**
             * @return true while Android Auto shows CanZE, so the connection must survive the phone
             * activity going to the background
             */
            get() = startedScreens > 0

        private const val NO_VALUE = "–"
    }
}
