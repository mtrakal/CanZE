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

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.model.Action;
import androidx.car.app.model.ItemList;
import androidx.car.app.model.ListTemplate;
import androidx.car.app.model.Row;
import androidx.car.app.model.Template;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import lu.fisch.canze.R;
import lu.fisch.canze.activities.MainActivity;
import lu.fisch.canze.actors.Field;
import lu.fisch.canze.actors.Fields;
import lu.fisch.canze.actors.VirtualField;
import lu.fisch.canze.classes.Sid;
import lu.fisch.canze.devices.Device;

/**
 * Main Android Auto screen for CanZE.
 * Displays key vehicle information on the Android Auto display.
 *
 * The fields are registered with the device as application fields (so they are polled whatever
 * screen the phone shows) and read once a second on the main thread. Reading instead of listening
 * survives MainActivity replacing the device and the field objects (every loadSettings).
 */
public class CanZeCarScreen extends Screen implements AaDemoManager.DemoDataListener {

    private static final int REFRESH_INTERVAL = 1000;
    // how often the device should query the fields shown in the car
    private static final int FIELD_INTERVAL = 2000;

    // number of started car screens: while > 0 the phone keeps the dongle connected in the background
    private static volatile int startedScreens = 0;

    // Dynamic field values map - stores the SID values received so far (main thread only)
    private final Map<String, Double> fieldValues = new HashMap<>();

    // the fields registered with registeredDevice, by SID
    private final Map<String, Field> registeredFields = new HashMap<>();
    private Device registeredDevice = null;

    // True once at least one real field value has been received from the device
    private boolean hasRealData = false;
    private boolean connected = false;
    private String lastShown = null;

    // SIDs to monitor (default or from Custom page)
    private String[] activeSids = null;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            refreshValues();
            handler.postDelayed(this, REFRESH_INTERVAL);
        }
    };

    /**
     * @return true while Android Auto shows CanZE, so the connection must survive the phone
     * activity going to the background
     */
    public static boolean isActive() {
        return startedScreens > 0;
    }

    public CanZeCarScreen(@NonNull CarContext carContext) {
        super(carContext);

        // Load custom fields from user's Custom page selection
        loadActiveSids();

        AaDemoManager.getInstance().addListener(this);
        getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override
            public void onStart(@NonNull LifecycleOwner owner) {
                startedScreens++;
                handler.post(refresh);
            }

            @Override
            public void onStop(@NonNull LifecycleOwner owner) {
                startedScreens--;
                handler.removeCallbacks(refresh);
            }

            @Override
            public void onDestroy(@NonNull LifecycleOwner owner) {
                AaDemoManager.getInstance().removeListener(CanZeCarScreen.this);
                unregisterFields();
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
                    Sid.UserSoC,
                    Sid.RealSoC,
                    Sid.RangeEstimate,
                    Sid.DcPowerIn,
                    Sid.HvTemp,
                    Sid.RealSpeed,
                    Sid.SOH
            };
        }

        // values are not known until they arrive: no defaults, missing ones are shown as "–"
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        // a pane shows only about 4 rows in most cars, a list shows more
        ItemList.Builder listBuilder = new ItemList.Builder();
        boolean isDemoActive = AaDemoManager.getInstance().isDemoActive();

        // Show welcome screen until demo is active, the dongle is connected or data arrives
        if (!isDemoActive && !connected && !hasRealData) {
            listBuilder.addItem(new Row.Builder()
                    .setTitle(getCarContext().getString(R.string.aa_connection_status_title))
                    .addText(getCarContext().getString(R.string.aa_connection_status_disconnected))
                    .build());
            listBuilder.addItem(new Row.Builder()
                    .setTitle(getCarContext().getString(R.string.aa_connection_instructions_title))
                    .addText(getCarContext().getString(R.string.aa_connection_instructions_text))
                    .build());
            return list(listBuilder, getCarContext().getString(R.string.app_name));
        }

        // Dynamically build rows based on active SIDs from Custom page
        if (activeSids != null) {
            for (String sid : activeSids) {
                Row row = buildRowForSid(sid);
                if (row != null) {
                    listBuilder.addItem(row);
                }
            }
        }

        String title = isDemoActive
                ? getCarContext().getString(R.string.app_name) + " " + getCarContext().getString(R.string.aa_demo_badge)
                : getCarContext().getString(R.string.app_name);
        return list(listBuilder, title);
    }

    @SuppressWarnings("deprecation") // setTitle/setHeaderAction: Header needs car API level 7
    private Template list(ItemList.Builder listBuilder, String title) {
        return new ListTemplate.Builder()
                .setSingleList(listBuilder.build())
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
            value = Double.NaN; // not received yet, shown as "–"
        }

        switch (sid) {
            // --- SOC / Battery health ---
            // Note: Sid.SoC == Sid.UserSoC == "42e.0", only one case allowed
            case Sid.UserSoC:
                return row(R.string.aa_user_soc_title, R.string.aa_format_percent, value);
            case Sid.RealSoC:
                return row(R.string.aa_real_soc_title, R.string.aa_format_percent, value);
            case Sid.SOH:
                return row(R.string.aa_soh_title, R.string.aa_format_percent, value);

            // --- Range / Energy ---
            case Sid.RangeEstimate:
                return row(R.string.aa_range_title, R.string.aa_format_km, value);
            case Sid.AvailableEnergy:
                return row(R.string.label_AvEner, R.string.aa_format_kwh, value);
            case Sid.Total_kWh:
                return row(R.string.label_TotKwh, R.string.aa_format_kwh0, value);
            case Sid.Counter_Full:
                return row(R.string.label_CountFull, R.string.aa_format_number, value);
            case Sid.Counter_Partial:
                return row(R.string.label_CountPartial, R.string.aa_format_number, value);

            // --- Speed / Trip ---
            case Sid.RealSpeed:
                return row(R.string.aa_speed_title, R.string.aa_format_kmh, value);
            case Sid.TripMeterB:
                return row(R.string.label_TripDistance, R.string.aa_format_km, value);
            case Sid.TripEnergyB:
                return row(R.string.label_TripEnergy, R.string.aa_format_kwh, value);
            case Sid.EVC_Odometer:
                return row(R.string.label_distance, R.string.aa_format_km, value);

            // --- Temperature ---
            case Sid.HvTemp:
                return row(R.string.aa_hv_temp_title, R.string.aa_format_celsius, value);
            case Sid.AverageBatteryTemperature:
                return row(R.string.label_BatteryTemperature, R.string.aa_format_celsius, value);
            case Sid.HvEvaporationTemp:
                return row(R.string.label_HVEvaporationTemp, R.string.aa_format_celsius, value);

            // --- HV Power / Voltage / Current ---
            case Sid.DcPowerIn:
                return row(R.string.aa_charging_power_title, R.string.aa_format_kw, value);
            case Sid.DcPowerOut:
                return row(R.string.label_DcPwr, R.string.aa_format_kw, value);
            case Sid.TractionBatteryVoltage:
                return row(R.string.label_Volt, R.string.aa_format_v1, value);
            case Sid.TractionBatteryCurrent:
                return row(R.string.label_Amps, R.string.aa_format_a, value);

            // --- Consumption ---
            case Sid.Instant_Consumption:
                return row(R.string.label_InstantConsumption, R.string.aa_format_kwh100km, value);
            case Sid.AverageConsumption:
                return row(R.string.label_TripConsumption, R.string.aa_format_kwh100km, value);
            case Sid.WorstAverageConsumption:
                return row(R.string.label_kWh100km, R.string.aa_format_kwh100km, value);
            case Sid.BestAverageConsumption:
                return row(R.string.label_kWh100km, R.string.aa_format_kwh100km, value);

            // --- Torque ---
            case Sid.TotalPositiveTorque:
                return row(R.string.label_driver_torque_request, R.string.aa_format_nm, value);
            case Sid.TotalNegativeTorque:
                return row(R.string.label_WheelTorque, R.string.aa_format_nm, value);
            case Sid.TotalPotentialResistiveWheelsTorque:
                return row(R.string.label_WheelTorque, R.string.aa_format_nm, value);
            case Sid.FrictionTorque:
                return row(R.string.label_diff_friction_torque, R.string.aa_format_nm, value);
            case Sid.ElecBrakeTorque:
                return row(R.string.label_ElecBrakeWheelsTorqueApplied, R.string.aa_format_nm, value);

            // --- Charging ---
            case Sid.MaxCharge:
                return row(R.string.label_max_charge, R.string.aa_format_a, value);
            case Sid.ACPilot:
                return row(R.string.label_max_pilot, R.string.aa_format_a, value);
            case Sid.AvailableChargingPower:
                return row(R.string.label_AvChPwr, R.string.aa_format_kw, value);
            case Sid.PlugConnected:
                return rowText(R.string.label_Plug,
                        value > 0 ? R.string.aa_plug_connected : R.string.aa_plug_disconnected);
            case Sid.MainsActivePower:
                return row(R.string.label_MainsActivePowerConsumed, R.string.aa_format_kw, value);
            case Sid.Phase1currentRMS:
            case Sid.Phase2CurrentRMS:
            case Sid.Phase3CurrentRMS:
                return row(R.string.label_phaseCurrent, R.string.aa_format_a, value);
            case Sid.PhaseVoltage1:
            case Sid.PhaseVoltage2:
            case Sid.PhaseVoltage3:
                return row(R.string.label_PhaseVoltage, R.string.aa_format_v0, value);
            case Sid.InterPhaseVoltage12:
            case Sid.InterPhaseVoltage23:
            case Sid.InterPhaseVoltage31:
                return row(R.string.label_InterPhaseVoltage, R.string.aa_format_v0, value);

            // --- 12V Battery ---
            case Sid.Aux12V:
                return row(R.string.label_12V, R.string.aa_format_v2, value);
            case Sid.Aux12A:
                return row(R.string.label_12A, R.string.aa_format_a, value);
            case Sid.DcLoad:
                return row(R.string.label_DcLoad, R.string.aa_format_w, value);
            case Sid.AuxStatus:
                return row(R.string.label_AuxStatus, R.string.aa_format_number, value);
            case Sid.VehicleState:
                return row(R.string.label_vehiclestate, R.string.aa_format_number, value);
            case Sid.VoltageUnderLoad:
                return row(R.string.label_VoltageLoad, R.string.aa_format_v2, value);
            case Sid.CurrentUnderLoad:
                return row(R.string.label_CurrentLoad, R.string.aa_format_a, value);

            // --- Climate ---
            case Sid.EngineFanSpeed:
                return row(R.string.label_EngineFanSpeed, R.string.aa_format_percent, value);
            case Sid.HvCoolingState:
                return row(R.string.label_HVCoolingState, R.string.aa_format_number, value);
            case Sid.Pressure:
                return row(R.string.label_ACPressure, R.string.aa_format_bar, value);
            case Sid.BatteryConditioningMode:
                return row(R.string.label_HVBatConditioningMode, R.string.aa_format_number, value);
            case Sid.ThermalComfortPower:
                return row(R.string.label_ThermalComfortPower, R.string.aa_format_kw, value);

            // --- Tires ---
            case Sid.TireFLPressure:
                return row(R.string.label_TireFL, R.string.aa_format_kpa, value);
            case Sid.TireFRPressure:
                return row(R.string.label_TireFR, R.string.aa_format_kpa, value);
            case Sid.TireRLPressure:
                return row(R.string.label_TireRL, R.string.aa_format_kpa, value);
            case Sid.TireRRPressure:
                return row(R.string.label_TireRR, R.string.aa_format_kpa, value);
            case Sid.TireFLState:
                return row(R.string.label_TireFL, R.string.aa_format_number, value);
            case Sid.TireFRState:
                return row(R.string.label_TireFR, R.string.aa_format_number, value);
            case Sid.TireRLState:
                return row(R.string.label_TireRL, R.string.aa_format_number, value);
            case Sid.TireRRState:
                return row(R.string.label_TireRR, R.string.aa_format_number, value);

            // --- Misc ---
            case Sid.HvKilometers:
                return row(R.string.label_HKM, R.string.aa_format_km, value);
            case Sid.BcbTesterAwake:
                return rowText(R.string.label_ChaStatus,
                        value > 0 ? R.string.aa_bcb_awake : R.string.aa_bcb_sleeping);

            default:
                return new Row.Builder()
                        .setTitle("SID: " + sid)
                        .addText(Double.isNaN(value) ? NO_VALUE : fmt("%.2f", value))
                        .build();
        }
    }

    private static final String NO_VALUE = "–";

    /** Builds a Row using a label string resource and a format string resource with a double value. */
    private Row row(int titleRes, int formatRes, double value) {
        return new Row.Builder()
                .setTitle(getCarContext().getString(titleRes))
                .addText(Double.isNaN(value)
                        ? NO_VALUE
                        : String.format(Locale.getDefault(), getCarContext().getString(formatRes), value))
                .build();
    }

    /** Builds a Row using two string resources (title + text, no formatting). */
    private Row rowText(int titleRes, int textRes) {
        return new Row.Builder()
                .setTitle(getCarContext().getString(titleRes))
                .addText(getCarContext().getString(textRes))
                .build();
    }

    private Row row(String title, String text) {
        return new Row.Builder().setTitle(title).addText(text).build();
    }

    private String fmt(String format, Object... args) {
        return String.format(Locale.getDefault(), format, args);
    }

    /**
     * Registers the shown fields with the current device (again, when MainActivity replaced the
     * device or the fields), reads their values and redraws when something changed.
     */
    private void refreshValues() {
        try {
            Device device = MainActivity.device;
            Fields fields = MainActivity.fields;
            connected = device != null && device.isConnected();
            if (device != null && fields != null && activeSids != null) {
                if (device != registeredDevice) {
                    unregisterFields();
                    registeredDevice = device;
                }
                boolean demo = AaDemoManager.getInstance().isDemoActive();
                for (String sid : activeSids) {
                    Field field = fields.getBySID(sid);
                    if (field == null) continue;
                    if (registeredFields.get(sid) != field) {
                        // also registers the real fields a virtual field is computed from
                        device.addApplicationField(field, FIELD_INTERVAL);
                        registeredFields.put(sid, field);
                    }
                    double value = field.getValue();
                    if (!demo && !Double.isNaN(value)) {
                        fieldValues.put(sid, value);
                        hasRealData = true;
                    }
                }
            }
        } catch (Exception e) {
            MainActivity.debug("CanZeCarScreen: refresh failed: " + e.getMessage());
        }
        invalidateIfChanged();
    }

    private void unregisterFields() {
        Device device = registeredDevice;
        if (device != null) {
            for (Field field : registeredFields.values()) {
                if (field instanceof VirtualField) {
                    for (Field realField : ((VirtualField) field).getFields()) {
                        device.removeApplicationField(realField);
                    }
                } else {
                    device.removeApplicationField(field);
                }
            }
            // MainActivity's own application fields (speed for the safe driving mode) may have
            // been among them
            MainActivity mainActivity = MainActivity.getInstance();
            if (mainActivity != null) mainActivity.registerApplicationFields();
        }
        registeredFields.clear();
        registeredDevice = null;
    }

    /**
     * Redraw only on a change: the host limits how often templates may be updated.
     */
    private void invalidateIfChanged() {
        String shown = connected + " " + hasRealData + " " + AaDemoManager.getInstance().isDemoActive() + " " + fieldValues;
        if (!shown.equals(lastShown)) {
            lastShown = shown;
            invalidate();
        }
    }

    // --- AaDemoManager.DemoDataListener ---

    @Override
    public void onDemoDataUpdate(String sid, double value) {
        fieldValues.put(sid, value);
        invalidateIfChanged();
    }

    @Override
    public void onDemoStateChanged(boolean active) {
        if (!active) {
            // Demo stopped – forget the demo values, real ones are read again
            fieldValues.clear();
            hasRealData = false;
        }
        invalidateIfChanged();
    }
}
