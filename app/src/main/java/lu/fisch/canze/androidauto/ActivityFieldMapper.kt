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

package lu.fisch.canze.androidauto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import lu.fisch.canze.classes.ActivityRegistry;
import lu.fisch.canze.classes.Sid;

/**
 * Maps activity IDs to their field SIDs for Android Auto display.
 * SIDs are taken directly from each activity's initListeners() method.
 */
class ActivityFieldMapper {

    private static final Map<Integer, String[]> ACTIVITY_FIELDS = new LinkedHashMap<>();

    static {
        // ConsumptionActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CONSUMPTION, new String[]{
                Sid.TotalPositiveTorque,
                Sid.TotalNegativeTorque,
                Sid.TotalPotentialResistiveWheelsTorque,
                Sid.Instant_Consumption,
        });

        // ChargingActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CHARGING, new String[]{
                Sid.MaxCharge,
                Sid.UserSoC,
                Sid.RealSoC,
                Sid.SOH,
                Sid.RangeEstimate,
                Sid.DcPowerIn,
                Sid.AvailableChargingPower,
                Sid.HvTemp,
        });

        // BatteryActivity - uses widgets, only BatterySerial in initListeners, skip
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_BATTERY, new String[]{
                Sid.SOH,
                Sid.RealSoC,
                Sid.UserSoC,
                Sid.HvTemp,
                Sid.TractionBatteryVoltage,
        });

        // DrivingActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_DRIVING, new String[]{
                Sid.RealSpeed,
                Sid.SoC,
                Sid.RangeEstimate,
                Sid.TotalPositiveTorque,
                Sid.TotalNegativeTorque,
                Sid.TripMeterB,
                Sid.TripEnergyB,
                Sid.EVC_Odometer,
        });

        // ClimaTechActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CLIMATE, new String[]{
                Sid.EngineFanSpeed,
                Sid.HvCoolingState,
                Sid.HvEvaporationTemp,
                Sid.Pressure,
                Sid.BatteryConditioningMode,
                Sid.ThermalComfortPower,
        });

        // BrakingActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_BRAKING, new String[]{
                Sid.TotalPotentialResistiveWheelsTorque,
                Sid.FrictionTorque,
                Sid.ElecBrakeTorque,
        });

        // SpeedcontrolActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_AVERAGE_SPEED, new String[]{
                Sid.RealSpeed,
                Sid.TripMeterB,
        });

        // ChargingTechActivity.initListeners() - key fields (full list is very long)
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CHARGING_TECH, new String[]{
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
        });

        // DtcActivity - no addField calls
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_DTC_READOUT, new String[]{
                Sid.UserSoC,
        });

        // ChargingGraphActivity - no addField calls, uses widgets
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CHARGING_GRAPHS, new String[]{
                Sid.DcPowerIn,
                Sid.UserSoC,
                Sid.RealSoC,
        });

        // FirmwareActivity - no addField calls
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_FIRMWARE, new String[]{
                Sid.SOH,
                Sid.UserSoC,
        });

        // PredictionActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CHARGING_PREDICTION, new String[]{
                Sid.RangeEstimate,
                Sid.AvailableChargingPower,
                Sid.UserSoC,
                Sid.AverageBatteryTemperature,
                Sid.SOH,
        });

        // ElmTestActivity - no addField calls
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_ELM_TESTING, new String[]{
                Sid.UserSoC,
                Sid.RealSpeed,
        });

        // ChargingHistActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CHARGING_HISTORY, new String[]{
                Sid.Total_kWh,
                Sid.Counter_Full,
                Sid.Counter_Partial,
        });

        // AuxBattTechActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_12_VOLT_BATT, new String[]{
                Sid.Aux12V,
                Sid.Aux12A,
                Sid.DcLoad,
                Sid.AuxStatus,
                Sid.VehicleState,
                Sid.VoltageUnderLoad,
                Sid.CurrentUnderLoad,
        });

        // LeakCurrentsActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_LEAK_CURRENTS, new String[]{
                Sid.BcbTesterAwake,
                Sid.SOH,
                Sid.UserSoC,
        });

        // TiresActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_TIRES, new String[]{
                Sid.TireFLPressure,
                Sid.TireFRPressure,
                Sid.TireRLPressure,
                Sid.TireRRPressure,
                Sid.TireFLState,
                Sid.TireFRState,
                Sid.TireRLState,
                Sid.TireRRState,
        });

        // HeatmapCellvoltageActivity - generates SIDs dynamically, show summary fields
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_VOLTAGE_HEATMAP, new String[]{
                Sid.TractionBatteryVoltage,
                Sid.UserSoC,
                Sid.HvTemp,
        });

        // HeatmapBatcompActivity - generates SIDs dynamically, show summary fields
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_TEMPERATURE_HEATMAP, new String[]{
                Sid.AverageBatteryTemperature,
                Sid.HvTemp,
                Sid.UserSoC,
        });

        // RangeActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_RANGE, new String[]{
                Sid.RangeEstimate,
                Sid.AvailableEnergy,
                Sid.AverageConsumption,
                Sid.WorstAverageConsumption,
                Sid.BestAverageConsumption,
        });

        // DashActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_ALL_DATA, new String[]{
                Sid.UserSoC,
                Sid.RealSoC,
                Sid.RangeEstimate,
                Sid.RealSpeed,
                Sid.HvTemp,
                Sid.DcPowerIn,
                Sid.SOH,
        });

        // DashActivity.initListeners()
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_DASH, new String[]{
                Sid.TotalPotentialResistiveWheelsTorque,
                Sid.Instant_Consumption,
                Sid.TotalPositiveTorque,
                Sid.TotalNegativeTorque,
        });

        // ResearchActivity - no addField calls
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_RESEARCH, new String[]{
                Sid.UserSoC,
                Sid.RealSpeed,
        });

        // FieldTestActivity - no addField calls (user-configurable)
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_FIELD_TEST, new String[]{
                Sid.UserSoC,
                Sid.RealSpeed,
        });
    }

    /**
     * Returns aggregated list of unique SIDs for selected Custom page activities.
     * Returns null if no activities selected (use default fields).
     */
    static String[] getAggregatedSids(List<Integer> selectedActivityIds) {
        if (selectedActivityIds == null || selectedActivityIds.isEmpty()) {
            return null;
        }

        // LinkedHashMap preserves insertion order and ensures uniqueness
        Map<String, Boolean> uniqueSids = new LinkedHashMap<>();
        for (Integer activityId : selectedActivityIds) {
            String[] sids = ACTIVITY_FIELDS.get(activityId);
            if (sids != null) {
                for (String sid : sids) {
                    uniqueSids.put(sid, true);
                }
            }
        }

        if (uniqueSids.isEmpty()) {
            return null;
        }

        return uniqueSids.keySet().toArray(new String[0]);
    }

    /**
     * Returns list of activity IDs selected on Custom page.
     */
    static List<Integer> getSelectedActivityIds() {
        List<Integer> ids = new ArrayList<>();
        try {
            if (lu.fisch.canze.activities.MainActivity.getInstance() == null ||
                    lu.fisch.canze.activities.MainActivity.getInstance().getBaseContext() == null) {
                return ids;
            }
            lu.fisch.canze.classes.ActivityRegistry registry = lu.fisch.canze.classes.ActivityRegistry.getInstance();
            if (registry == null) return ids;

            registry.loadSelection();

            for (int i = 0; i < registry.selectedSize(); i++) {
                lu.fisch.canze.classes.Activity activity = registry.selectedGet(i);
                if (activity != null) {
                    int activityId = registry.getPos(activity);
                    if (activityId >= 0 && activityId <= ActivityRegistry.ACTIVITY_FIELD_TEST) {
                        ids.add(activityId);
                    }
                }
            }
        } catch (Exception e) {
            lu.fisch.canze.activities.MainActivity.debug("ActivityFieldMapper: " + e.getMessage());
        }
        return ids;
    }
}
