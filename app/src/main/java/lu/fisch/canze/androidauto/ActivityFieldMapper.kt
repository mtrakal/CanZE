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

import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.classes.ActivityRegistry
import lu.fisch.canze.classes.ActivityRegistry.Companion.instance
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.logging.AppLog

/**
 * Maps activity IDs to their field SIDs for Android Auto display.
 * SIDs are taken directly from each activity's initListeners() method.
 */
internal object ActivityFieldMapper {
    private val ACTIVITY_FIELDS: MutableMap<Int, Array<String>> = LinkedHashMap()

    init {
        // ConsumptionActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_CONSUMPTION,
            arrayOf<String>(
                Sid.TotalPositiveTorque,
                Sid.TotalNegativeTorque,
                Sid.TotalPotentialResistiveWheelsTorque,
                Sid.Instant_Consumption,
            ),
        )

        // ChargingActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_CHARGING,
            arrayOf<String>(
                Sid.MaxCharge,
                Sid.UserSoC,
                Sid.RealSoC,
                Sid.SOH,
                Sid.RangeEstimate,
                Sid.DcPowerIn,
                Sid.AvailableChargingPower,
                Sid.HvTemp,
            ),
        )

        // BatteryActivity - uses widgets, only BatterySerial in initListeners, skip
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_BATTERY,
            arrayOf<String>(
                Sid.SOH,
                Sid.RealSoC,
                Sid.UserSoC,
                Sid.HvTemp,
                Sid.TractionBatteryVoltage,
            ),
        )

        // DrivingActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_DRIVING,
            arrayOf<String>(
                Sid.RealSpeed,
                Sid.SoC,
                Sid.RangeEstimate,
                Sid.TotalPositiveTorque,
                Sid.TotalNegativeTorque,
                Sid.TripMeterB,
                Sid.TripEnergyB,
                Sid.EVC_Odometer,
            ),
        )

        // ClimaTechActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_CLIMATE,
            arrayOf<String>(
                Sid.EngineFanSpeed,
                Sid.HvCoolingState,
                Sid.HvEvaporationTemp,
                Sid.Pressure,
                Sid.BatteryConditioningMode,
                Sid.ThermalComfortPower,
            ),
        )

        // BrakingActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_BRAKING,
            arrayOf<String>(
                Sid.TotalPotentialResistiveWheelsTorque,
                Sid.FrictionTorque,
                Sid.ElecBrakeTorque,
            ),
        )

        // SpeedcontrolActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_AVERAGE_SPEED,
            arrayOf<String>(
                Sid.RealSpeed,
                Sid.TripMeterB,
            ),
        )

        // ChargingTechActivity.initListeners() - key fields (full list is very long)
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_CHARGING_TECH,
            arrayOf<String>(
                Sid.MaxCharge,
                Sid.ACPilot,
                Sid.PlugConnected,
                Sid.UserSoC,
                Sid.RealSoC,
                Sid.AvailableChargingPower,
                Sid.AvailableEnergy,
                Sid.SOH,
                Sid.RangeEstimate,
                Sid.TractionBatteryVoltage,
                Sid.TractionBatteryCurrent,
                Sid.MainsActivePower,
            ),
        )

        // DtcActivity - no addField calls
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_DTC_READOUT,
            arrayOf<String>(
                Sid.UserSoC,
            ),
        )

        // ChargingGraphActivity - no addField calls, uses widgets
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_CHARGING_GRAPHS,
            arrayOf<String>(
                Sid.DcPowerIn,
                Sid.UserSoC,
                Sid.RealSoC,
            ),
        )

        // FirmwareActivity - no addField calls
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_FIRMWARE,
            arrayOf<String>(
                Sid.SOH,
                Sid.UserSoC,
            ),
        )

        // PredictionActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_CHARGING_PREDICTION,
            arrayOf<String>(
                Sid.RangeEstimate,
                Sid.AvailableChargingPower,
                Sid.UserSoC,
                Sid.AverageBatteryTemperature,
                Sid.SOH,
            ),
        )

        // ElmTestActivity - no addField calls
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_ELM_TESTING,
            arrayOf<String>(
                Sid.UserSoC,
                Sid.RealSpeed,
            ),
        )

        // ChargingHistActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_CHARGING_HISTORY,
            arrayOf<String>(
                Sid.Total_kWh,
                Sid.Counter_Full,
                Sid.Counter_Partial,
            ),
        )

        // AuxBattTechActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_12_VOLT_BATT,
            arrayOf<String>(
                Sid.Aux12V,
                Sid.Aux12A,
                Sid.DcLoad,
                Sid.AuxStatus,
                Sid.VehicleState,
                Sid.VoltageUnderLoad,
                Sid.CurrentUnderLoad,
            ),
        )

        // LeakCurrentsActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_LEAK_CURRENTS,
            arrayOf<String>(
                Sid.BcbTesterAwake,
                Sid.SOH,
                Sid.UserSoC,
            ),
        )

        // TiresActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_TIRES,
            arrayOf<String>(
                Sid.TireFLPressure,
                Sid.TireFRPressure,
                Sid.TireRLPressure,
                Sid.TireRRPressure,
                Sid.TireFLState,
                Sid.TireFRState,
                Sid.TireRLState,
                Sid.TireRRState,
            ),
        )

        // HeatmapCellvoltageActivity - generates SIDs dynamically, show summary fields
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_VOLTAGE_HEATMAP,
            arrayOf<String>(
                Sid.TractionBatteryVoltage,
                Sid.UserSoC,
                Sid.HvTemp,
            ),
        )

        // HeatmapBatcompActivity - generates SIDs dynamically, show summary fields
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_TEMPERATURE_HEATMAP,
            arrayOf<String>(
                Sid.AverageBatteryTemperature,
                Sid.HvTemp,
                Sid.UserSoC,
            ),
        )

        // RangeActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_RANGE,
            arrayOf<String>(
                Sid.RangeEstimate,
                Sid.AvailableEnergy,
                Sid.AverageConsumption,
                Sid.WorstAverageConsumption,
                Sid.BestAverageConsumption,
            ),
        )

        // DashActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_ALL_DATA,
            arrayOf<String>(
                Sid.UserSoC,
                Sid.RealSoC,
                Sid.RangeEstimate,
                Sid.RealSpeed,
                Sid.HvTemp,
                Sid.DcPowerIn,
                Sid.SOH,
            ),
        )

        // DashActivity.initListeners()
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_DASH,
            arrayOf<String>(
                Sid.TotalPotentialResistiveWheelsTorque,
                Sid.Instant_Consumption,
                Sid.TotalPositiveTorque,
                Sid.TotalNegativeTorque,
            ),
        )

        // ResearchActivity - no addField calls
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_RESEARCH,
            arrayOf<String>(
                Sid.UserSoC,
                Sid.RealSpeed,
            ),
        )

        // FieldTestActivity - no addField calls (user-configurable)
        ACTIVITY_FIELDS.put(
            ActivityRegistry.ACTIVITY_FIELD_TEST,
            arrayOf<String>(
                Sid.UserSoC,
                Sid.RealSpeed,
            ),
        )
    }

    /**
     * Returns aggregated list of unique SIDs for selected Custom page activities.
     * Returns null if no activities selected (use default fields).
     */
    fun getAggregatedSids(selectedActivityIds: List<Int?>?): Array<String>? {
        if (selectedActivityIds == null || selectedActivityIds.isEmpty()) {
            return null
        }

        // LinkedHashMap preserves insertion order and ensures uniqueness
        val uniqueSids: MutableMap<String, Boolean> = LinkedHashMap()
        for (activityId in selectedActivityIds) {
            val sids = ACTIVITY_FIELDS.get(activityId)
            if (sids != null) {
                for (sid in sids) {
                    uniqueSids.put(sid, true)
                }
            }
        }

        if (uniqueSids.isEmpty()) {
            return null
        }

        return uniqueSids.keys.toTypedArray()
    }

    val selectedActivityIds: MutableList<Int?>
        /**
         * Returns list of activity IDs selected on Custom page.
         */
        get() {
            val ids: MutableList<Int?> = ArrayList<Int?>()
            try {
                if (MainActivity.getInstance() == null ||
                    MainActivity.getInstance().baseContext == null
                ) {
                    return ids
                }
                val registry = instance
                if (registry == null) return ids

                registry.loadSelection()

                for (i in 0..<registry.selectedSize()) {
                    val activity = registry.selectedGet(i)
                    if (activity != null) {
                        val activityId = registry.getPos(activity)
                        if (activityId >= 0 && activityId <= ActivityRegistry.ACTIVITY_FIELD_TEST) {
                            ids.add(activityId)
                        }
                    }
                }
            } catch (e: Exception) {
                AppLog.d("ActivityFieldMapper: " + e.message)
            }
            return ids
        }
}
