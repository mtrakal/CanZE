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
import java.util.Random
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.logging.AppLog

/**
 * Manages Android Auto demo mode.
 * Sends random fake data for all SIDs from user's Custom page selection.
 */
class AaDemoManager private constructor() {
    interface DemoDataListener {
        fun onDemoDataUpdate(sid: String?, value: Double)
        fun onDemoStateChanged(active: Boolean)
    }

    var isDemoActive: Boolean = false
        private set
    private val handler = Handler(Looper.getMainLooper())
    private val random = Random()
    private val listeners: MutableList<DemoDataListener> = ArrayList<DemoDataListener>()

    // Active SIDs to generate demo data for (from Custom page or defaults)
    private var activeSids: Array<String>? = null

    private val tickRunnable: Runnable = object : Runnable {
        override fun run() {
            if (!this@AaDemoManager.isDemoActive) return
            tickDemoData()
            handler.postDelayed(this, UPDATE_INTERVAL_MS)
        }
    }

    fun addListener(listener: DemoDataListener?) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener)
        }
    }

    fun removeListener(listener: DemoDataListener?) {
        listeners.remove(listener)
    }

    /** Starts demo mode. Does nothing if already active.  */
    fun startDemo() {
        if (this.isDemoActive) return

        // Load active SIDs from Custom page (or use defaults)
        loadActiveSids()

        this.isDemoActive = true
        notifyStateChanged(true)

        handler.postDelayed(tickRunnable, UPDATE_INTERVAL_MS)
    }

    /** Stops demo mode. Does nothing if not active.  */
    fun stopDemo() {
        if (!this.isDemoActive) return
        this.isDemoActive = false
        handler.removeCallbacks(tickRunnable)
        notifyStateChanged(false)
    }

    /** Toggles demo mode. Returns new state.  */
    fun toggleDemo(): Boolean {
        if (this.isDemoActive) {
            stopDemo()
        } else {
            startDemo()
        }
        return this.isDemoActive
    }

    private fun loadActiveSids() {
        try {
            val selectedIds = ActivityFieldMapper.selectedActivityIds
            activeSids = ActivityFieldMapper.getAggregatedSids(selectedIds)
        } catch (e: Exception) {
            AppLog.d("AaDemoManager: " + e.message)
            activeSids = null
        }

        if (activeSids.isNullOrEmpty()) {
            activeSids = arrayOf<String>( //                    SID_USER_SOC, SID_REAL_SOC, SID_RANGE_ESTIMATE,
                //                    SID_DC_POWER_IN, SID_HV_TEMP, SID_SPEED,
                SID_SOH,
            )
        }
    }

    // Sends random value in a realistic range for each SID
    private fun tickDemoData() {
        if (activeSids == null) return

        for (sid in activeSids) {
            val value = randomValueForSid(sid)
            notifyData(sid, value)
        }
    }

    /**
     * Returns a random value in a realistic range for the given SID.
     * Uses Sid.java constants for matching.
     */
    private fun randomValueForSid(sid: String): Double {
        when (sid) {
            Sid.UserSoC, Sid.RealSoC, Sid.SOH -> return 50 + random.nextDouble() * 50

            // 50-100%

            Sid.RealSpeed -> return random.nextDouble() * 130

            Sid.RangeEstimate -> return 50 + random.nextDouble() * 200

            Sid.HvTemp, Sid.AverageBatteryTemperature, Sid.HvEvaporationTemp -> return 15 + random.nextDouble() * 30

            Sid.DcPowerIn, Sid.DcPowerOut, Sid.ThermalComfortPower, Sid.MainsActivePower -> return random.nextDouble() * 50

            Sid.Aux12V, Sid.VoltageUnderLoad -> return 11.5 + random.nextDouble() * 3

            Sid.Aux12A, Sid.CurrentUnderLoad -> return random.nextDouble() * 30

            Sid.DcLoad -> return random.nextDouble() * 2000

            Sid.TractionBatteryVoltage -> return 300 + random.nextDouble() * 120

            Sid.TractionBatteryCurrent -> return -200 + random.nextDouble() * 400

            Sid.MaxCharge, Sid.ACPilot, Sid.AvailableChargingPower, Sid.Phase1currentRMS, Sid.Phase2CurrentRMS, Sid.Phase3CurrentRMS -> return random.nextDouble() *
                32

            Sid.AvailableEnergy -> return random.nextDouble() * 40

            Sid.Instant_Consumption, Sid.AverageConsumption, Sid.WorstAverageConsumption, Sid.BestAverageConsumption -> return 5 + random.nextDouble() * 25

            Sid.TotalPositiveTorque, Sid.TotalNegativeTorque, Sid.TotalPotentialResistiveWheelsTorque, Sid.FrictionTorque, Sid.ElecBrakeTorque ->
                return -200 +
                    random.nextDouble() * 400

            Sid.EVC_Odometer -> return random.nextDouble() * 200000

            Sid.TripMeterB -> return random.nextDouble() * 1000

            Sid.TripEnergyB -> return random.nextDouble() * 200

            Sid.Total_kWh -> return random.nextDouble() * 100000

            Sid.Counter_Full, Sid.Counter_Partial -> return random.nextDouble() * 2000

            Sid.TireFLPressure, Sid.TireFRPressure, Sid.TireRLPressure, Sid.TireRRPressure -> return 200 + random.nextDouble() * 100

            Sid.TireFLState, Sid.TireFRState, Sid.TireRLState, Sid.TireRRState, Sid.AuxStatus, Sid.VehicleState, Sid.PlugConnected, Sid.BatteryConditioningMode, Sid.HvCoolingState -> return random.nextInt(
                4,
            ).toDouble()

            Sid.PhaseVoltage1, Sid.PhaseVoltage2, Sid.PhaseVoltage3, Sid.InterPhaseVoltage12, Sid.InterPhaseVoltage23, Sid.InterPhaseVoltage31 ->
                return 200 +
                    random.nextDouble() * 40

            Sid.Pressure -> return random.nextDouble() * 30

            Sid.EngineFanSpeed -> return random.nextDouble() * 100

            Sid.HvKilometers -> return random.nextDouble() * 200000

            Sid.BcbTesterAwake -> return random.nextInt(2).toDouble()

            else -> return random.nextDouble() * 100
        }
    }

    private fun notifyData(sid: String?, value: Double) {
        for (l in ArrayList<DemoDataListener>(listeners)) {
            l.onDemoDataUpdate(sid, value)
        }
    }

    private fun notifyStateChanged(active: Boolean) {
        for (l in ArrayList<DemoDataListener>(listeners)) {
            l.onDemoStateChanged(active)
        }
    }

    companion object {
        // Default SID constants (using Sid.java)
        val SID_USER_SOC: String = Sid.UserSoC
        val SID_REAL_SOC: String = Sid.RealSoC
        val SID_RANGE_ESTIMATE: String = Sid.RangeEstimate
        val SID_DC_POWER_IN: String = Sid.DcPowerIn
        val SID_HV_TEMP: String = Sid.HvTemp
        val SID_SPEED: String = Sid.RealSpeed
        val SID_SOH: String = Sid.SOH

        private const val UPDATE_INTERVAL_MS: Long = 1500

        private var holder: AaDemoManager? = null

        @JvmStatic
        val instance: AaDemoManager
            get() = holder ?: AaDemoManager().also { holder = it }
    }
}
