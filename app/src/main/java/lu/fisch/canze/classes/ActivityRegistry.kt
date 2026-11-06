package lu.fisch.canze.classes

import java.util.Collections
import lu.fisch.canze.R
import lu.fisch.canze.activities.AllDataActivity
import lu.fisch.canze.activities.AuxBattTechActivity
import lu.fisch.canze.activities.BatteryActivity
import lu.fisch.canze.activities.BrakingActivity
import lu.fisch.canze.activities.ChargingActivity
import lu.fisch.canze.activities.ChargingGraphActivity
import lu.fisch.canze.activities.ChargingHistActivity
import lu.fisch.canze.activities.ChargingTechActivity
import lu.fisch.canze.activities.ClimaTechActivity
import lu.fisch.canze.activities.ConsumptionActivity
import lu.fisch.canze.activities.DashActivity
import lu.fisch.canze.activities.DrivingActivity
import lu.fisch.canze.activities.DtcActivity
import lu.fisch.canze.activities.ElmTestActivity
import lu.fisch.canze.activities.FieldTestActivity
import lu.fisch.canze.activities.FirmwareActivity
import lu.fisch.canze.activities.HeatmapBatcompActivity
import lu.fisch.canze.activities.HeatmapCellvoltageActivity
import lu.fisch.canze.activities.LeakCurrentsActivity
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.activities.PredictionActivity
import lu.fisch.canze.activities.RangeActivity
import lu.fisch.canze.activities.ResearchActivity
import lu.fisch.canze.activities.SpeedcontrolActivity
import lu.fisch.canze.activities.TiresActivity
import lu.fisch.canze.fragments.CustomFragment

class ActivityRegistry private constructor() {
    private val activities = ArrayList<Activity>()
    private val selected = ArrayList<Activity?>()

    fun loadSelection() {
        selected.clear()
        // avoid crash on context problem
        if (MainActivity.getInstance().baseContext == null) return

        val settings = MainActivity.getInstance().getSharedPreferences(MainActivity.PREFERENCES_FILE, 0)
        //SharedPreferences.Editor editor = settings.edit();
        for (i in 0..<CustomFragment.BUTTONCOUNT) {
            val act = settings.getInt("buttonC" + i, -1)
            if (act != -1) {
                selected.add(activities.get(act))
            }
        }
    }


    init {
        /*// main
        activities.add(new Activity("CONSUMPTION", @drawable/button_consumption",ConsumptionActivity.class));
        activities.add(new Activity("CHARGING","@drawable/button_charge",ChargingActivity.class));
        activities.add(new Activity("BATTERY","@drawable/button_battery",BatteryActivity.class));
        activities.add(new Activity("DRIVING","@drawable/button_drive",DrivingActivity.class));
        activities.add(new Activity("CLIMATE","@drawable/button_climate",ClimaTechActivity.class));
        activities.add(new Activity("BRAKING","@drawable/button_brake",BrakingActivity.class));
        activities.add(new Activity("AVG SPEED","@drawable/button_speedcam",SpeedcontrolActivity.class));
        // technical
        activities.add(new Activity("CHARGING TECH","@drawable/button_charge", ChargingTechActivity.class));
        activities.add(new Activity("CHARGING GRAPHS","@drawable/button_charging_graphs", ChargingGraphActivity.class));
        activities.add(new Activity("CHARGING PREDICTION","@drawable/button_prediction", PredictionActivity.class));
        activities.add(new Activity("CHARGING HISTORY","@drawable/button_charginghist", ChargingHistActivity.class));
        activities.add(new Activity("LEAK CURRENTS","@drawable/button_leak", LeakCurrentsActivity.class));
        activities.add(new Activity("VOLTAGE HEATMAP","@drawable/button_lightning", HeatmapCellvoltageActivity.class));
        activities.add(new Activity("RANGE","@drawable/button_range", RangeActivity.class));
        activities.add(new Activity("DTC READOUT","@drawable/button_attention", DtcActivity.class));
        activities.add(new Activity("FIRMWARE","@drawable/button_firmware", FirmwareActivity.class));
        activities.add(new Activity("ELM TESTING","@drawable/button_elm327", ElmTestActivity.class));
        activities.add(new Activity("12 VOLT BATT","@drawable/button_auxbat", AuxBattTechActivity.class));
        activities.add(new Activity("TIRES","@drawable/button_tire", TiresActivity.class));
        activities.add(new Activity("TEMPERATURE HEATMAP","@drawable/button_batterytemp", HeatmapBatcompActivity.class));
        activities.add(new Activity("ALL DATA","@drawable/button_alldata", AllDataActivity.class));
        // experimental
        activities.add(new Activity("DASH","@drawable/button_dash", DashActivity.class));
        activities.add(new Activity("RESEARCH","@drawable/button_microscope", ResearchActivity.class));
        activities.add(new Activity("FIELD TEST","@drawable/button_test", FieldTestActivity.class));*/

        // main

        activities.add(Activity(ACTIVITY_CONSUMPTION, R.string.button_Consumption, R.drawable.button_consumption, ConsumptionActivity::class.java))
        activities.add(Activity(ACTIVITY_CHARGING, R.string.button_Charging, R.drawable.button_charge, ChargingActivity::class.java))
        activities.add(Activity(ACTIVITY_BATTERY, R.string.button_Battery, R.drawable.button_battery, BatteryActivity::class.java))
        activities.add(Activity(ACTIVITY_DRIVING, R.string.button_Driving, R.drawable.button_drive, DrivingActivity::class.java))
        activities.add(Activity(ACTIVITY_CLIMATE, R.string.button_Climate, R.drawable.button_climate, ClimaTechActivity::class.java))
        activities.add(Activity(ACTIVITY_BRAKING, R.string.button_Braking, R.drawable.button_brake, BrakingActivity::class.java))
        activities.add(Activity(ACTIVITY_AVERAGE_SPEED, R.string.button_speedcontrol, R.drawable.button_speedcam, SpeedcontrolActivity::class.java))
        // technical
        activities.add(Activity(ACTIVITY_CHARGING_TECH, R.string.button_ChargingTech, R.drawable.button_charge, ChargingTechActivity::class.java))
        activities.add(Activity(ACTIVITY_DTC_READOUT, R.string.button_DtcReadout, R.drawable.button_attention, DtcActivity::class.java))
        activities.add(Activity(ACTIVITY_CHARGING_GRAPHS, R.string.button_ChargingGraphs, R.drawable.button_charging_graphs, ChargingGraphActivity::class.java))
        activities.add(Activity(ACTIVITY_FIRMWARE, R.string.button_Firmware, R.drawable.button_firmware, FirmwareActivity::class.java))
        activities.add(Activity(ACTIVITY_CHARGING_PREDICTION, R.string.button_ChargingPrediction, R.drawable.button_prediction, PredictionActivity::class.java))
        activities.add(Activity(ACTIVITY_ELM_TESTING, R.string.button_ElmTesting, R.drawable.button_elm327, ElmTestActivity::class.java))
        activities.add(Activity(ACTIVITY_CHARGING_HISTORY, R.string.button_chargingHistory, R.drawable.button_charginghist, ChargingHistActivity::class.java))
        activities.add(Activity(ACTIVITY_12_VOLT_BATT, R.string.button_AuxBatt, R.drawable.button_auxbat, AuxBattTechActivity::class.java))
        activities.add(Activity(ACTIVITY_LEAK_CURRENTS, R.string.button_LeakCurrents, R.drawable.button_leak, LeakCurrentsActivity::class.java))
        activities.add(Activity(ACTIVITY_TIRES, R.string.button_Tires, R.drawable.button_tire, TiresActivity::class.java))
        activities.add(Activity(ACTIVITY_VOLTAGE_HEATMAP, R.string.button_HeatmapVoltage, R.drawable.button_lightning, HeatmapCellvoltageActivity::class.java))
        activities.add(Activity(ACTIVITY_TEMPERATURE_HEATMAP, R.string.button_HeatmapTemperature, R.drawable.button_batterytemp, HeatmapBatcompActivity::class.java))
        activities.add(Activity(ACTIVITY_RANGE, R.string.button_Range, R.drawable.button_range, RangeActivity::class.java))
        activities.add(Activity(ACTIVITY_ALL_DATA, R.string.button_AllData, R.drawable.button_alldata, AllDataActivity::class.java))
        // experimental
        activities.add(Activity(ACTIVITY_DASH, R.string.button_Dash, R.drawable.button_dash, DashActivity::class.java))
        activities.add(Activity(ACTIVITY_RESEARCH, R.string.button_Research, R.drawable.button_microscope, ResearchActivity::class.java))
        activities.add(Activity(ACTIVITY_FIELD_TEST, R.string.button_FieldTest, R.drawable.button_test, FieldTestActivity::class.java))

        // sort by title
        Collections.sort(activities, Comparator<Activity> { o1, o2 -> o1.title.compareTo(o2.title) })

        loadSelection()
    }

    fun get(index: Int): Activity? {
        if (index >= 0 && index < activities.size) return activities.get(index)
        return null
    }

    fun getById(id: Int): Activity? {
        for (i in activities.indices) {
            val a: Activity = activities.get(i)
            if (a.id == id) return a
        }
        return null
    }

    fun getByTitle(title: String?): Activity? {
        for (i in activities.indices) {
            val a: Activity = activities.get(i)
            if (a.title == title) return a
        }
        return null
    }

    fun size(): Int {
        return activities.size
    }

    fun selectedGet(index: Int): Activity? {
        if (index >= 0 && index < selected.size) return selected.get(index)
        return null
    }

    fun selectedSize(): Int {
        return selected.size
    }

    fun getActivities(): ArrayList<String?> {
        val result = ArrayList<String?>()
        for (i in activities.indices) {
            result.add(activities.get(i).title)
        }
        return result
    }

    fun getSelected(): ArrayList<String?> {
        val result = ArrayList<String?>()
        for (i in selected.indices) {
            result.add(selected.get(i)!!.title)
        }
        return result
    }

    fun addToSelected(index: Int) {
        if (index >= 0 && index < activities.size) selected.add(activities.get(index))
    }

    fun removeFromSelected(index: Int) {
        if (index >= 0 && index < selected.size) selected.removeAt(index)
    }

    fun getPos(a: Activity?): Int {
        return activities.indexOf(a)
    }

    fun moveSelectedUp(index: Int): Boolean {
        if (index > 0 && index < selected.size) {
            val a: Activity? = selected.get(index)
            selected.removeAt(index)
            selected.add(index - 1, a)
            return true
        }
        return false
    }

    fun moveSelectedDown(index: Int): Boolean {
        if (index >= 0 && index < selected.size - 1) {
            val a: Activity? = selected.get(index)
            selected.removeAt(index)
            selected.add(index + 1, a)
            return true
        }
        return false
    }


    companion object {
        private var registry: ActivityRegistry? = null

        const val ACTIVITY_CONSUMPTION: Int = 0
        const val ACTIVITY_CHARGING: Int = 1
        const val ACTIVITY_BATTERY: Int = 2
        const val ACTIVITY_DRIVING: Int = 3
        const val ACTIVITY_CLIMATE: Int = 4
        const val ACTIVITY_BRAKING: Int = 5
        const val ACTIVITY_AVERAGE_SPEED: Int = 6
        const val ACTIVITY_CHARGING_TECH: Int = 7
        const val ACTIVITY_DTC_READOUT: Int = 8
        const val ACTIVITY_CHARGING_GRAPHS: Int = 9
        const val ACTIVITY_FIRMWARE: Int = 10
        const val ACTIVITY_CHARGING_PREDICTION: Int = 11
        const val ACTIVITY_ELM_TESTING: Int = 12
        const val ACTIVITY_CHARGING_HISTORY: Int = 13
        const val ACTIVITY_12_VOLT_BATT: Int = 14
        const val ACTIVITY_LEAK_CURRENTS: Int = 15
        const val ACTIVITY_TIRES: Int = 16
        const val ACTIVITY_VOLTAGE_HEATMAP: Int = 17
        const val ACTIVITY_TEMPERATURE_HEATMAP: Int = 18
        const val ACTIVITY_RANGE: Int = 19
        const val ACTIVITY_ALL_DATA: Int = 20
        const val ACTIVITY_DASH: Int = 21
        const val ACTIVITY_RESEARCH: Int = 22
        const val ACTIVITY_FIELD_TEST: Int = 23

        val ACTIVITIES_MAIN: IntArray = intArrayOf(
            ACTIVITY_CONSUMPTION,
            ACTIVITY_CHARGING,
            ACTIVITY_BATTERY,
            ACTIVITY_DRIVING,
            ACTIVITY_CLIMATE,
            ACTIVITY_BRAKING,
            ACTIVITY_AVERAGE_SPEED
        )
        val ACTIVITIES_TECHNICAL: IntArray = intArrayOf(
            ACTIVITY_CHARGING_TECH,
            ACTIVITY_DTC_READOUT,
            ACTIVITY_CHARGING_GRAPHS,
            ACTIVITY_FIRMWARE,
            ACTIVITY_CHARGING_PREDICTION,
            ACTIVITY_ELM_TESTING,
            ACTIVITY_CHARGING_HISTORY,
            ACTIVITY_12_VOLT_BATT,
            ACTIVITY_LEAK_CURRENTS,
            ACTIVITY_TIRES,
            ACTIVITY_VOLTAGE_HEATMAP,
            ACTIVITY_TEMPERATURE_HEATMAP,
            ACTIVITY_RANGE,
            ACTIVITY_ALL_DATA
        )
        val ACTIVITIES_EXPERIMENTAL: IntArray = intArrayOf(
            ACTIVITY_DASH,
            ACTIVITY_RESEARCH,
            ACTIVITY_FIELD_TEST
        )

        @JvmStatic
        val instance: ActivityRegistry
            get() {
                if (registry == null) registry = ActivityRegistry()
                return registry!!
            }
    }
}
