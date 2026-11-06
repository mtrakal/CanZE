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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import lu.fisch.canze.classes.Sid;

/**
 * Manages Android Auto demo mode.
 * Sends random fake data for all SIDs from user's Custom page selection.
 */
public class AaDemoManager {

    public interface DemoDataListener {
        void onDemoDataUpdate(String sid, double value);
        void onDemoStateChanged(boolean active);
    }

    // Default SID constants (using Sid.java)
    static final String SID_USER_SOC       = Sid.UserSoC;
    static final String SID_REAL_SOC       = Sid.RealSoC;
    static final String SID_RANGE_ESTIMATE = Sid.RangeEstimate;
    static final String SID_DC_POWER_IN    = Sid.DcPowerIn;
    static final String SID_HV_TEMP        = Sid.HvTemp;
    static final String SID_SPEED          = Sid.RealSpeed;
    static final String SID_SOH            = Sid.SOH;

    private static final long UPDATE_INTERVAL_MS = 1500;

    private static AaDemoManager instance;

    private boolean demoActive = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final List<DemoDataListener> listeners = new ArrayList<>();

    // Active SIDs to generate demo data for (from Custom page or defaults)
    private String[] activeSids = null;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!demoActive) return;
            tickDemoData();
            handler.postDelayed(this, UPDATE_INTERVAL_MS);
        }
    };

    private AaDemoManager() {}

    public static AaDemoManager getInstance() {
        if (instance == null) {
            instance = new AaDemoManager();
        }
        return instance;
    }

    public boolean isDemoActive() {
        return demoActive;
    }

    public void addListener(DemoDataListener listener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(DemoDataListener listener) {
        listeners.remove(listener);
    }

    /** Starts demo mode. Does nothing if already active. */
    public void startDemo() {
        if (demoActive) return;

        // Load active SIDs from Custom page (or use defaults)
        loadActiveSids();

        demoActive = true;
        notifyStateChanged(true);

        handler.postDelayed(tickRunnable, UPDATE_INTERVAL_MS);
    }

    /** Stops demo mode. Does nothing if not active. */
    public void stopDemo() {
        if (!demoActive) return;
        demoActive = false;
        handler.removeCallbacks(tickRunnable);
        notifyStateChanged(false);
    }

    /** Toggles demo mode. Returns new state. */
    public boolean toggleDemo() {
        if (demoActive) {
            stopDemo();
        } else {
            startDemo();
        }
        return demoActive;
    }

    private void loadActiveSids() {
        try {
            List<Integer> selectedIds = ActivityFieldMapper.getSelectedActivityIds();
            activeSids = ActivityFieldMapper.getAggregatedSids(selectedIds);
        } catch (Exception e) {
            lu.fisch.canze.activities.MainActivity.debug("AaDemoManager: " + e.getMessage());
            activeSids = null;
        }

        if (activeSids == null || activeSids.length == 0) {
            activeSids = new String[]{
//                    SID_USER_SOC, SID_REAL_SOC, SID_RANGE_ESTIMATE,
//                    SID_DC_POWER_IN, SID_HV_TEMP, SID_SPEED,
                    SID_SOH
            };
        }
    }

    // Sends random value in a realistic range for each SID
    private void tickDemoData() {
        if (activeSids == null) return;

        for (String sid : activeSids) {
            double value = randomValueForSid(sid);
            notifyData(sid, value);
        }
    }

    /**
     * Returns a random value in a realistic range for the given SID.
     * Uses Sid.java constants for matching.
     */
    private double randomValueForSid(String sid) {
        switch (sid) {
            // SOC values: 0-100%
            // Note: Sid.SoC == Sid.UserSoC == "42e.0", cannot have both as case labels
            case Sid.UserSoC: // covers Sid.SoC too
            case Sid.RealSoC:
            case Sid.SOH:
                return 50 + random.nextDouble() * 50;  // 50-100%

            // Speed: 0-130 km/h
            case Sid.RealSpeed:
                return random.nextDouble() * 130;

            // Range: 50-250 km
            case Sid.RangeEstimate:
                return 50 + random.nextDouble() * 200;

            // Temperature values: 15-45°C
            case Sid.HvTemp:
            case Sid.AverageBatteryTemperature:
            case Sid.HvEvaporationTemp:
                return 15 + random.nextDouble() * 30;

            // Power: 0-50 kW
            case Sid.DcPowerIn:
            case Sid.DcPowerOut:
            case Sid.ThermalComfortPower:
            case Sid.MainsActivePower:
                return random.nextDouble() * 50;

            // 12V voltage: 11.5-14.5V
            case Sid.Aux12V:
            case Sid.VoltageUnderLoad:
                return 11.5 + random.nextDouble() * 3;

            // 12V current: 0-30A
            case Sid.Aux12A:
            case Sid.CurrentUnderLoad:
                return random.nextDouble() * 30;

            // DC load: 0-2000W
            case Sid.DcLoad:
                return random.nextDouble() * 2000;

            // Traction battery voltage: 300-420V
            case Sid.TractionBatteryVoltage:
                return 300 + random.nextDouble() * 120;

            // Traction battery current: -200 to 200A
            case Sid.TractionBatteryCurrent:
                return -200 + random.nextDouble() * 400;

            // Charging current: 0-32A
            case Sid.MaxCharge:
            case Sid.ACPilot:
            case Sid.AvailableChargingPower:
            case Sid.Phase1currentRMS:
            case Sid.Phase2CurrentRMS:
            case Sid.Phase3CurrentRMS:
                return random.nextDouble() * 32;

            // Available energy: 0-40 kWh
            case Sid.AvailableEnergy:
                return random.nextDouble() * 40;

            // Consumption: 5-30 kWh/100km
            case Sid.Instant_Consumption:
            case Sid.AverageConsumption:
            case Sid.WorstAverageConsumption:
            case Sid.BestAverageConsumption:
                return 5 + random.nextDouble() * 25;

            // Torque: -200 to 200 Nm
            case Sid.TotalPositiveTorque:
            case Sid.TotalNegativeTorque:
            case Sid.TotalPotentialResistiveWheelsTorque:
            case Sid.FrictionTorque:
            case Sid.ElecBrakeTorque:
                return -200 + random.nextDouble() * 400;

            // Odometer / trip: 0-200000 km
            case Sid.EVC_Odometer:
                return random.nextDouble() * 200000;

            // Trip meter: 0-1000 km
            case Sid.TripMeterB:
                return random.nextDouble() * 1000;

            // Trip energy: 0-200 kWh
            case Sid.TripEnergyB:
                return random.nextDouble() * 200;

            // Total kWh: 0-100000 kWh
            case Sid.Total_kWh:
                return random.nextDouble() * 100000;

            // Counters: 0-2000
            case Sid.Counter_Full:
            case Sid.Counter_Partial:
                return random.nextDouble() * 2000;

            // Tire pressure: 200-300 kPa
            case Sid.TireFLPressure:
            case Sid.TireFRPressure:
            case Sid.TireRLPressure:
            case Sid.TireRRPressure:
                return 200 + random.nextDouble() * 100;

            // Tire state / status: 0-3
            case Sid.TireFLState:
            case Sid.TireFRState:
            case Sid.TireRLState:
            case Sid.TireRRState:
            case Sid.AuxStatus:
            case Sid.VehicleState:
            case Sid.PlugConnected:
            case Sid.BatteryConditioningMode:
            case Sid.HvCoolingState:
                return (double) random.nextInt(4);

            // Mains voltage: 200-240V
            case Sid.PhaseVoltage1:
            case Sid.PhaseVoltage2:
            case Sid.PhaseVoltage3:
            case Sid.InterPhaseVoltage12:
            case Sid.InterPhaseVoltage23:
            case Sid.InterPhaseVoltage31:
                return 200 + random.nextDouble() * 40;

            // Pressure (climate): 0-30 bar
            case Sid.Pressure:
                return random.nextDouble() * 30;

            // Fan speed: 0-100%
            case Sid.EngineFanSpeed:
                return random.nextDouble() * 100;

            // HV km: 0-200000
            case Sid.HvKilometers:
                return random.nextDouble() * 200000;

            // BCB tester: 0 or 1
            case Sid.BcbTesterAwake:
                return (double) random.nextInt(2);

            default:
                return random.nextDouble() * 100;
        }
    }

    private void notifyData(String sid, double value) {
        for (DemoDataListener l : new ArrayList<>(listeners)) {
            l.onDemoDataUpdate(sid, value);
        }
    }

    private void notifyStateChanged(boolean active) {
        for (DemoDataListener l : new ArrayList<>(listeners)) {
            l.onDemoStateChanged(active);
        }
    }
}
