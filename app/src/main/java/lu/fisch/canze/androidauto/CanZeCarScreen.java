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

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.model.Action;
import androidx.car.app.model.Pane;
import androidx.car.app.model.PaneTemplate;
import androidx.car.app.model.Row;
import androidx.car.app.model.Template;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import java.util.Locale;

import lu.fisch.canze.R;
import lu.fisch.canze.activities.MainActivity;
import lu.fisch.canze.actors.Field;
import lu.fisch.canze.actors.Fields;
import lu.fisch.canze.interfaces.FieldListener;

/**
 * Main Android Auto screen for CanZE.
 * Displays key vehicle information on the Android Auto display.
 */
public class CanZeCarScreen extends Screen implements FieldListener, AaDemoManager.DemoDataListener {

    // SID constants for monitored data
    private static final String SID_USER_SOC = "42e.0";
    private static final String SID_REAL_SOC = "654.25";
    private static final String SID_RANGE_ESTIMATE = "654.42";
    private static final String SID_DC_POWER_IN = "800.6101.24";
    private static final String SID_HV_TEMP = "42e.44";
    private static final String SID_SPEED = "5d7.0";
    private static final String SID_SOH = "658.33";

    // Dynamic field values map for custom fields
    private final java.util.Map<String, Double> fieldValues = new java.util.HashMap<>();

    // Legacy field storage (for compatibility with demo manager)
    private double userSoc = 0.0;
    private double realSoc = 0.0;
    private double rangeEstimate = 0.0;
    private double dcPowerIn = 0.0;
    private double hvTemp = 0.0;
    private double speed = 0.0;
    private double soh = 100.0;

    private boolean isRegistered = false;
    // True once at least one real field value has been received from the device
    private boolean hasRealData = false;

    // SIDs to monitor (default or from Custom page)
    private String[] activeSids = null;

    public CanZeCarScreen(@NonNull CarContext carContext) {
        super(carContext);

        // Load custom fields from user's Custom page selection
        loadActiveSids();

        AaDemoManager.getInstance().addListener(this);
        getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override
            public void onDestroy(@NonNull LifecycleOwner owner) {
                AaDemoManager.getInstance().removeListener(CanZeCarScreen.this);
                unregisterFieldListeners();
            }
        });
    }

    /**
     * Loads active SIDs based on user's Custom page selection.
     * If Custom page is empty, uses default SIDs.
     */
    private void loadActiveSids() {
        try {
            java.util.List<Integer> selectedIds = ActivityFieldMapper.getSelectedActivityIds();
            activeSids = ActivityFieldMapper.getAggregatedSids(selectedIds);
        } catch (Exception e) {
            MainActivity.debug("CanZeCarScreen: Error loading custom SIDs: " + e.getMessage());
            activeSids = null;
        }

        // If no custom selection or no mappings found, use default fields
        if (activeSids == null || activeSids.length == 0) {
            activeSids = new String[]{
                    SID_USER_SOC,
                    SID_REAL_SOC,
                    SID_RANGE_ESTIMATE,
                    SID_DC_POWER_IN,
                    SID_HV_TEMP,
                    SID_SPEED,
                    SID_SOH
            };
        }

        // Initialize all field values to 0
        for (String sid : activeSids) {
            fieldValues.put(sid, 0.0);
        }

        // Set default for SOH if included
        if (fieldValues.containsKey(SID_SOH)) {
            fieldValues.put(SID_SOH, 100.0);
        }
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        Pane.Builder paneBuilder = new Pane.Builder();

        // Check vehicle connection and demo state.
        // device != null is not enough for HTTP gateway – it is always instantiated even
        // when no address is configured. We require a non-empty address as well.
        boolean isConnected = MainActivity.device != null
                && MainActivity.fields != null
                && MainActivity.getBluetoothDeviceAddress() != null
                && !MainActivity.getBluetoothDeviceAddress().isEmpty();
        boolean isDemoActive = AaDemoManager.getInstance().isDemoActive();

        // Register field listeners as soon as a real device is available
        if (isConnected && !isRegistered) {
            registerFieldListeners();
        }

        // Show welcome screen until demo is active or real data starts arriving
        if (!isDemoActive && !hasRealData) {
            paneBuilder.addRow(new Row.Builder()
                    .setTitle(getCarContext().getString(R.string.aa_connection_status_title))
                    .addText(getCarContext().getString(R.string.aa_connection_status_disconnected))
                    .build());
            paneBuilder.addRow(new Row.Builder()
                    .setTitle(getCarContext().getString(R.string.aa_connection_instructions_title))
                    .addText(getCarContext().getString(R.string.aa_connection_instructions_text))
                    .build());
            return new PaneTemplate.Builder(paneBuilder.build())
                    .setTitle(getCarContext().getString(R.string.app_name))
                    .setHeaderAction(Action.APP_ICON)
                    .build();
        }


        // Dynamically build rows based on active SIDs from Custom page
        if (activeSids != null) {
            for (String sid : activeSids) {
                Row row = buildRowForSid(sid);
                if (row != null) {
                    paneBuilder.addRow(row);
                }
            }
        }

        String title = isDemoActive
                ? getCarContext().getString(R.string.app_name) + " " + getCarContext().getString(R.string.aa_demo_badge)
                : getCarContext().getString(R.string.app_name);

        return new PaneTemplate.Builder(paneBuilder.build())
                .setTitle(title)
                .setHeaderAction(Action.APP_ICON)
                .build();
    }

    /**
     * Builds a Row for display based on SID.
     * Returns null if SID is unknown or should not be displayed.
     */
    private Row buildRowForSid(String sid) {
        Double value = fieldValues.get(sid);
        if (value == null) {
            value = 0.0; // Fallback
        }

        switch (sid) {
            case SID_USER_SOC:
                return new Row.Builder()
                        .setTitle(getCarContext().getString(R.string.aa_user_soc_title))
                        .addText(String.format(Locale.getDefault(), getCarContext().getString(R.string.aa_format_percent), value))
                        .build();

            case SID_REAL_SOC:
                return new Row.Builder()
                        .setTitle(getCarContext().getString(R.string.aa_real_soc_title))
                        .addText(String.format(Locale.getDefault(), getCarContext().getString(R.string.aa_format_percent), value))
                        .build();

            case SID_RANGE_ESTIMATE:
                return new Row.Builder()
                        .setTitle(getCarContext().getString(R.string.aa_range_title))
                        .addText(String.format(Locale.getDefault(), getCarContext().getString(R.string.aa_format_km), value))
                        .build();

            case SID_SPEED:
                return new Row.Builder()
                        .setTitle(getCarContext().getString(R.string.aa_speed_title))
                        .addText(String.format(Locale.getDefault(), getCarContext().getString(R.string.aa_format_kmh), value))
                        .build();

            case SID_HV_TEMP:
                return new Row.Builder()
                        .setTitle(getCarContext().getString(R.string.aa_hv_temp_title))
                        .addText(String.format(Locale.getDefault(), getCarContext().getString(R.string.aa_format_celsius), value))
                        .build();

            case SID_DC_POWER_IN:
                // Only show charging power if value > 0.1 kW
                if (value > 0.1) {
                    return new Row.Builder()
                            .setTitle(getCarContext().getString(R.string.aa_charging_power_title))
                            .addText(String.format(Locale.getDefault(), getCarContext().getString(R.string.aa_format_kw), value))
                            .build();
                }
                return null; // Don't show if not charging

            case SID_SOH:
                return new Row.Builder()
                        .setTitle(getCarContext().getString(R.string.aa_soh_title))
                        .addText(String.format(Locale.getDefault(), getCarContext().getString(R.string.aa_format_percent), value))
                        .build();

            default:
                // Unknown SID - show with generic formatting
                return new Row.Builder()
                        .setTitle("SID: " + sid)
                        .addText(String.format(Locale.getDefault(), "%.2f", value))
                        .build();
        }
    }

    private void registerFieldListeners() {
        try {
            Fields fields = MainActivity.fields;
            if (fields != null && activeSids != null) {
                for (String sid : activeSids) {
                    Field field = fields.getBySID(sid);
                    if (field != null) {
                        field.addListener(this);
                    }
                }
                isRegistered = true;
            }
        } catch (Exception e) {
            MainActivity.debug("CanZeCarScreen: Error registering listeners: " + e.getMessage());
        }
    }

    private void unregisterFieldListeners() {
        try {
            if (isRegistered && MainActivity.fields != null && activeSids != null) {
                Fields fields = MainActivity.fields;
                for (String sid : activeSids) {
                    Field field = fields.getBySID(sid);
                    if (field != null) {
                        field.removeListener(this);
                    }
                }
                isRegistered = false;
            }
        } catch (Exception e) {
            MainActivity.debug("CanZeCarScreen: Error unregistering listeners: " + e.getMessage());
        }
    }

    // --- FieldListener ---

    @Override
    public void onFieldUpdateEvent(Field field) {
        if (field == null) return;
        String sid = field.getSID();
        double value = field.getValue();

        // Store in dynamic map
        fieldValues.put(sid, value);

        // Also update legacy fields for backwards compatibility and demo
        switch (sid) {
            case SID_USER_SOC:
                userSoc = value;
                break;
            case SID_REAL_SOC:
                realSoc = value;
                break;
            case SID_RANGE_ESTIMATE:
                rangeEstimate = value;
                break;
            case SID_DC_POWER_IN:
                dcPowerIn = value;
                break;
            case SID_HV_TEMP:
                hvTemp = value;
                break;
            case SID_SPEED:
                speed = value;
                break;
            case SID_SOH:
                soh = value;
                break;
        }
        hasRealData = true;
        invalidate();
    }

    // --- AaDemoManager.DemoDataListener ---

    @Override
    public void onDemoDataUpdate(String sid, double value) {
        // Store in dynamic map
        fieldValues.put(sid, value);

        // Also update legacy fields for backwards compatibility
        switch (sid) {
            case SID_USER_SOC:
                userSoc = value;
                break;
            case SID_REAL_SOC:
                realSoc = value;
                break;
            case SID_RANGE_ESTIMATE:
                rangeEstimate = value;
                break;
            case SID_DC_POWER_IN:
                dcPowerIn = value;
                break;
            case SID_HV_TEMP:
                hvTemp = value;
                break;
            case SID_SPEED:
                speed = value;
                break;
            case SID_SOH:
                soh = value;
                break;
        }
        invalidate();
    }

    @Override
    public void onDemoStateChanged(boolean active) {
        if (!active) {
            // Demo stopped – clear all values and return to welcome screen
            for (String sid : fieldValues.keySet()) {
                fieldValues.put(sid, 0.0);
            }
            // Reset legacy fields
            userSoc = realSoc = rangeEstimate = dcPowerIn = hvTemp = speed = 0.0;
            soh = 100.0;
            // Also reset SOH in map if present
            if (fieldValues.containsKey(SID_SOH)) {
                fieldValues.put(SID_SOH, 100.0);
            }
            hasRealData = false;
        }
        invalidate();
    }
}
