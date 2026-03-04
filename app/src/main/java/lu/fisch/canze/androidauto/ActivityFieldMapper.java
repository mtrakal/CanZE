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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import lu.fisch.canze.classes.ActivityRegistry;

/**
 * Maps activity IDs to their key field SIDs for Android Auto display.
 * This allows AA to show relevant data based on user's Custom page selection.
 */
class ActivityFieldMapper {

    private static final Map<Integer, String[]> ACTIVITY_FIELDS = new HashMap<>();

    static {
        // MAIN activities

        // Consumption - key fields for consumption monitoring
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CONSUMPTION, new String[]{
                "42e.0",    // User SOC
                "654.42",   // Range estimate
                "5d7.0"     // Speed
        });

        // Charging - key fields for charging monitoring
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CHARGING, new String[]{
                "42e.0",        // User SOC
                "654.25",       // Real SOC
                "800.6101.24",  // DC power in
                "42e.44"        // HV battery temp
        });

        // Battery - key battery health fields
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_BATTERY, new String[]{
                "42e.0",    // User SOC
                "654.25",   // Real SOC
                "658.33",   // SOH
                "42e.44"    // HV battery temp
        });

        // Driving - key driving fields
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_DRIVING, new String[]{
                "5d7.0",    // Speed
                "654.42",   // Range estimate
                "42e.0"     // User SOC
        });

        // Climate - key climate fields
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CLIMATE, new String[]{
                "42e.44",       // HV battery temp
                "42e.0",        // User SOC (climate affects battery)
                "800.6101.24"   // DC power (climate power consumption)
        });

        // Braking - key braking/regen fields
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_BRAKING, new String[]{
                "5d7.0",    // Speed
                "42e.0"     // User SOC (regen affects SOC)
        });

        // Average speed
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_AVERAGE_SPEED, new String[]{
                "5d7.0",    // Speed
                "654.42"    // Range estimate
        });

        // TECHNICAL activities

        // Charging tech - detailed charging fields
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CHARGING_TECH, new String[]{
                "42e.0",        // User SOC
                "654.25",       // Real SOC
                "800.6101.24",  // DC power in
                "42e.44"        // HV battery temp
        });

        // DTC Readout - show basic status
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_DTC_READOUT, new String[]{
                "42e.0",    // User SOC
                "5d7.0"     // Speed
        });

        // Charging graphs - same as charging
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CHARGING_GRAPHS, new String[]{
                "42e.0",        // User SOC
                "654.25",       // Real SOC
                "800.6101.24",  // DC power in
                "42e.44"        // HV battery temp
        });

        // Firmware - basic system status
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_FIRMWARE, new String[]{
                "42e.0",    // User SOC
                "658.33"    // SOH
        });

        // Charging prediction - charging related
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CHARGING_PREDICTION, new String[]{
                "42e.0",        // User SOC
                "654.25",       // Real SOC
                "800.6101.24"   // DC power in
        });

        // ELM testing - basic diagnostics
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_ELM_TESTING, new String[]{
                "42e.0",    // User SOC
                "5d7.0"     // Speed
        });

        // Charging history - historical charging data
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_CHARGING_HISTORY, new String[]{
                "42e.0",    // User SOC
                "654.25"    // Real SOC
        });

        // 12V battery - auxiliary battery monitoring
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_12_VOLT_BATT, new String[]{
                "42e.0"     // User SOC (main battery affects 12V charging)
        });

        // Leak currents - battery monitoring
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_LEAK_CURRENTS, new String[]{
                "42e.0",    // User SOC
                "658.33"    // SOH
        });

        // Tires - driving related
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_TIRES, new String[]{
                "5d7.0",    // Speed
                "42e.0"     // User SOC
        });

        // Voltage heatmap - battery cell monitoring
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_VOLTAGE_HEATMAP, new String[]{
                "42e.0",    // User SOC
                "654.25",   // Real SOC
                "42e.44"    // HV battery temp
        });

        // Temperature heatmap - battery thermal monitoring
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_TEMPERATURE_HEATMAP, new String[]{
                "42e.44",   // HV battery temp
                "42e.0",    // User SOC
                "654.25"    // Real SOC
        });

        // Range - range estimation
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_RANGE, new String[]{
                "654.42",   // Range estimate
                "42e.0",    // User SOC
                "5d7.0"     // Speed
        });

        // All data - show comprehensive set
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_ALL_DATA, new String[]{
                "42e.0",        // User SOC
                "654.25",       // Real SOC
                "654.42",       // Range estimate
                "5d7.0",        // Speed
                "42e.44",       // HV battery temp
                "800.6101.24",  // DC power in
                "658.33"        // SOH
        });

        // EXPERIMENTAL activities

        // Dash - dashboard overview
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_DASH, new String[]{
                "5d7.0",    // Speed
                "42e.0",    // User SOC
                "654.42"    // Range estimate
        });

        // Research - comprehensive monitoring
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_RESEARCH, new String[]{
                "42e.0",        // User SOC
                "654.25",       // Real SOC
                "654.42",       // Range estimate
                "5d7.0",        // Speed
                "42e.44",       // HV battery temp
                "800.6101.24",  // DC power in
                "658.33"        // SOH
        });

        // Field test - diagnostic/testing
        ACTIVITY_FIELDS.put(ActivityRegistry.ACTIVITY_FIELD_TEST, new String[]{
                "42e.0",    // User SOC
                "5d7.0"     // Speed
        });
    }

    /**
     * Returns aggregated list of unique SIDs from user's selected Custom page activities.
     * If no custom activities selected, returns null (use default fields).
     *
     * @param selectedActivityIds List of activity IDs from Custom page
     * @return Array of unique SIDs, or null if empty selection
     */
    static String[] getAggregatedSids(List<Integer> selectedActivityIds) {
        if (selectedActivityIds == null || selectedActivityIds.isEmpty()) {
            return null;
        }

        // Use map to ensure uniqueness
        Map<String, Boolean> uniqueSids = new HashMap<>();

        for (Integer activityId : selectedActivityIds) {
            String[] sids = ACTIVITY_FIELDS.get(activityId);
            if (sids != null) {
                // Add only the FIRST (primary) SID for each activity
                // This ensures 1 activity = 1 displayed field in AA
                if (sids.length > 0) {
                    uniqueSids.put(sids[0], true);
                }
            }
        }

        // If no matching activities found, return default minimal set
        if (uniqueSids.isEmpty()) {
            return new String[]{"42e.0", "654.42", "5d7.0"}; // SOC, Range, Speed
        }

        return uniqueSids.keySet().toArray(new String[0]);
    }

    /**
     * Returns list of activity IDs selected on Custom page.
     * Handles cases where registry may not be initialized or selection is empty.
     */
    static List<Integer> getSelectedActivityIds() {
        List<Integer> ids = new ArrayList<>();

        try {
            // Check if MainActivity is properly initialized
            if (lu.fisch.canze.activities.MainActivity.getInstance() == null ||
                lu.fisch.canze.activities.MainActivity.getInstance().getBaseContext() == null) {
                lu.fisch.canze.activities.MainActivity.debug("ActivityFieldMapper: MainActivity not initialized yet, using defaults");
                return ids; // Empty list → will use default fields
            }

            ActivityRegistry registry = ActivityRegistry.getInstance();
            if (registry == null) {
                lu.fisch.canze.activities.MainActivity.debug("ActivityFieldMapper: ActivityRegistry is null");
                return ids; // Empty list
            }

            // Try to load selection (may fail if SharedPreferences not accessible)
            try {
                registry.loadSelection();
            } catch (Exception e) {
                lu.fisch.canze.activities.MainActivity.debug("ActivityFieldMapper: Failed to load selection: " + e.getMessage());
                return ids; // Empty list
            }

            // Get selected activities
            int selectedSize = registry.selectedSize();
            lu.fisch.canze.activities.MainActivity.debug("ActivityFieldMapper: Custom page has " + selectedSize + " activities");

            for (int i = 0; i < selectedSize; i++) {
                try {
                    lu.fisch.canze.classes.Activity activity = registry.selectedGet(i);
                    if (activity != null) {
                        int activityId = registry.getPos(activity);
                        // Validate activity ID is in valid range (0-23)
                        if (activityId >= 0 && activityId <= ActivityRegistry.ACTIVITY_FIELD_TEST) {
                            ids.add(activityId);
                            lu.fisch.canze.activities.MainActivity.debug("ActivityFieldMapper: Added activity ID " + activityId);
                        } else {
                            lu.fisch.canze.activities.MainActivity.debug("ActivityFieldMapper: Invalid activity ID " + activityId);
                        }
                    }
                } catch (Exception e) {
                    // Skip invalid activity
                    lu.fisch.canze.activities.MainActivity.debug("ActivityFieldMapper: Error at index " + i + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            // If any error occurs, return empty list (will use default fields)
            lu.fisch.canze.activities.MainActivity.debug("ActivityFieldMapper: Fatal error loading activities: " + e.getMessage());
        }

        return ids;
    }
}
