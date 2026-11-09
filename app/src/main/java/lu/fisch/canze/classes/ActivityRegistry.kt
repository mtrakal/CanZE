package lu.fisch.canze.classes

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import java.util.Collections
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.ui.navigation.Screen

class ActivityRegistry private constructor() {
    private val activities = ArrayList<Activity>()
    private val selected = ArrayList<Activity?>()

    fun loadSelection() {
        selected.clear()
        // avoid crash on context problem
        if (MainActivity.getInstance().baseContext == null) return

        val settings = CanZeApplication.container.settingsRepository
        for (i in 0..<BUTTONCOUNT) {
            val act = settings[SettingKeys.customButton(i)] ?: -1
            if (act != -1) {
                selected.add(activities.get(act))
            }
        }
    }

    private fun add(id: Int, @StringRes title: Int, @DrawableRes drawable: Int) {
        activities.add(Activity(id, title, drawable, SCREENS.getValue(id)))
    }

    init {
        // main
        add(ACTIVITY_CONSUMPTION, R.string.button_Consumption, R.drawable.button_consumption)
        add(ACTIVITY_CHARGING, R.string.button_Charging, R.drawable.button_charge)
        add(ACTIVITY_BATTERY, R.string.button_Battery, R.drawable.button_battery)
        add(ACTIVITY_DRIVING, R.string.button_Driving, R.drawable.button_drive)
        add(ACTIVITY_CLIMATE, R.string.button_Climate, R.drawable.button_climate)
        add(ACTIVITY_BRAKING, R.string.button_Braking, R.drawable.button_brake)
        add(ACTIVITY_AVERAGE_SPEED, R.string.button_speedcontrol, R.drawable.button_speedcam)
        // technical
        add(ACTIVITY_CHARGING_TECH, R.string.button_ChargingTech, R.drawable.button_charge)
        add(ACTIVITY_DTC_READOUT, R.string.button_DtcReadout, R.drawable.button_attention)
        add(ACTIVITY_CHARGING_GRAPHS, R.string.button_ChargingGraphs, R.drawable.button_charging_graphs)
        add(ACTIVITY_FIRMWARE, R.string.button_Firmware, R.drawable.button_firmware)
        add(ACTIVITY_CHARGING_PREDICTION, R.string.button_ChargingPrediction, R.drawable.button_prediction)
        add(ACTIVITY_ELM_TESTING, R.string.button_ElmTesting, R.drawable.button_elm327)
        add(ACTIVITY_CHARGING_HISTORY, R.string.button_chargingHistory, R.drawable.button_charginghist)
        add(ACTIVITY_12_VOLT_BATT, R.string.button_AuxBatt, R.drawable.button_auxbat)
        add(ACTIVITY_LEAK_CURRENTS, R.string.button_LeakCurrents, R.drawable.button_leak)
        add(ACTIVITY_TIRES, R.string.button_Tires, R.drawable.button_tire)
        add(ACTIVITY_VOLTAGE_HEATMAP, R.string.button_HeatmapVoltage, R.drawable.button_lightning)
        add(ACTIVITY_TEMPERATURE_HEATMAP, R.string.button_HeatmapTemperature, R.drawable.button_batterytemp)
        add(ACTIVITY_RANGE, R.string.button_Range, R.drawable.button_range)
        add(ACTIVITY_ALL_DATA, R.string.button_AllData, R.drawable.button_alldata)
        // experimental
        add(ACTIVITY_DASH, R.string.button_Dash, R.drawable.button_dash)
        add(ACTIVITY_RESEARCH, R.string.button_Research, R.drawable.button_microscope)
        add(ACTIVITY_FIELD_TEST, R.string.button_FieldTest, R.drawable.button_test)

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

    fun size(): Int = activities.size

    fun selectedGet(index: Int): Activity? {
        if (index >= 0 && index < selected.size) return selected.get(index)
        return null
    }

    fun selectedSize(): Int = selected.size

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

    fun getPos(a: Activity?): Int = activities.indexOf(a)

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
        /** Number of places on the custom tab (was `CustomFragment.BUTTONCOUNT`). */
        const val BUTTONCOUNT: Int = 14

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

        /** The screen each id opens. The ids are stored in the settings (startup screen, custom buttons): keep them. */
        val SCREENS: Map<Int, Screen> = mapOf(
            ACTIVITY_CONSUMPTION to Screen.Consumption,
            ACTIVITY_CHARGING to Screen.Charging,
            ACTIVITY_BATTERY to Screen.Battery,
            ACTIVITY_DRIVING to Screen.Driving,
            ACTIVITY_CLIMATE to Screen.ClimaTech,
            ACTIVITY_BRAKING to Screen.Braking,
            ACTIVITY_AVERAGE_SPEED to Screen.Speedcontrol,
            ACTIVITY_CHARGING_TECH to Screen.ChargingTech,
            ACTIVITY_DTC_READOUT to Screen.Dtc,
            ACTIVITY_CHARGING_GRAPHS to Screen.ChargingGraph,
            ACTIVITY_FIRMWARE to Screen.Firmware,
            ACTIVITY_CHARGING_PREDICTION to Screen.Prediction,
            ACTIVITY_ELM_TESTING to Screen.ElmTest,
            ACTIVITY_CHARGING_HISTORY to Screen.ChargingHist,
            ACTIVITY_12_VOLT_BATT to Screen.AuxBattTech,
            ACTIVITY_LEAK_CURRENTS to Screen.LeakCurrents,
            ACTIVITY_TIRES to Screen.Tires,
            ACTIVITY_VOLTAGE_HEATMAP to Screen.HeatmapCellvoltage,
            ACTIVITY_TEMPERATURE_HEATMAP to Screen.HeatmapBatcomp,
            ACTIVITY_RANGE to Screen.Range,
            ACTIVITY_ALL_DATA to Screen.AllData,
            ACTIVITY_DASH to Screen.Dash,
            ACTIVITY_RESEARCH to Screen.Research,
            ACTIVITY_FIELD_TEST to Screen.FieldTest,
        )

        val ACTIVITIES_MAIN: IntArray = intArrayOf(
            ACTIVITY_CONSUMPTION,
            ACTIVITY_CHARGING,
            ACTIVITY_BATTERY,
            ACTIVITY_DRIVING,
            ACTIVITY_CLIMATE,
            ACTIVITY_BRAKING,
            ACTIVITY_AVERAGE_SPEED,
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
            ACTIVITY_ALL_DATA,
        )
        val ACTIVITIES_EXPERIMENTAL: IntArray = intArrayOf(
            ACTIVITY_DASH,
            ACTIVITY_RESEARCH,
            ACTIVITY_FIELD_TEST,
        )

        @JvmStatic
        val instance: ActivityRegistry
            get() {
                if (registry == null) registry = ActivityRegistry()
                return registry!!
            }
    }
}
