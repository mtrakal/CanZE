package lu.fisch.canze.domain.charging

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.ObdRepository

/**
 * The values of the technical charging screen (was `ChargingTechActivity`), polled at the same
 * intervals: the BCB tester session once, the battery values every 5 s, the BCB "tester awake"
 * every 1.5 s, the charger (BCB) and CCS values as often as their frames come.
 *
 * In [altFieldsMode] the BCB version is read too: before version 0x0800 the pilot duty cycle has a
 * resolution of 1 instead of 0.5 ([setFieldResolution] sets it on the field definition, as the
 * activity did on every update of the version).
 */
class ObserveChargingTechUseCase(
    private val obd: ObdRepository,
    private val car: () -> Car,
    private val altFieldsMode: () -> Boolean,
    private val setFieldResolution: (sid: String, resolution: Double) -> Unit,
) {
    operator fun invoke(): Flow<ChargingTechValues> {
        val car = car()
        val bcbVersion: Flow<Unit> = if (altFieldsMode()) {
            // the first value is the current one, not an update: the activity reacted to updates only
            obd.observe(listOf(Sid.BcbVersion), ObdRepository.INTERVAL_FRAME_RATE)
                .drop(1)
                .onEach { values ->
                    val version = values[Sid.BcbVersion] ?: return@onEach
                    setFieldResolution(Sid.ACPilotDutyCycle, if (version.toInt() < BCB_FINE_PILOT_VERSION) 1.0 else PILOT_FINE_RESOLUTION)
                }
                .map { }
                .onStart { emit(Unit) }
        } else {
            flowOf(Unit)
        }
        return combine(
            obd.observe(listOf(Sid.BcbTesterInit), INTERVAL_ONCE),
            obd.observe(SLOW_SIDS, INTERVAL_SLOW),
            obd.observe(listOf(Sid.BcbTesterAwake), INTERVAL_AWAKE),
            obd.observe(chargerSids(car), ObdRepository.INTERVAL_FRAME_RATE),
            bcbVersion,
        ) { _, slow, _, charger, _ -> values(slow + charger) }
    }

    companion object {
        /** From this BCB version on the pilot duty cycle has half steps. */
        const val BCB_FINE_PILOT_VERSION = 0x0800
        const val PILOT_FINE_RESOLUTION = 0.5

        /** `Device.INTERVAL_ONCE`: poll once, then drop the field. */
        const val INTERVAL_ONCE = -2
        const val INTERVAL_SLOW = 5_000
        const val INTERVAL_AWAKE = 1_500

        val COMPARTMENT_TEMPERATURES: List<String> =
            (0 until ChargingTechValues.COMPARTMENTS).map { Sid.Preamble_CompartmentTemperatures + (32 + it * 24) }
        val BALANCING_BYTES: List<String> =
            (0 until ChargingTechValues.COMPARTMENTS).map { Sid.Preamble_BalancingBytes + (16 + it * 8) }

        /** Polled every 5 s. */
        val SLOW_SIDS: List<String> = listOf(
            Sid.MaxCharge, Sid.ACPilot, Sid.PlugConnected, Sid.UserSoC, Sid.RealSoC, Sid.AvailableChargingPower,
            Sid.AvailableEnergy, Sid.SOH, Sid.RangeEstimate, Sid.HvKilometers, Sid.TractionBatteryVoltage,
            Sid.TractionBatteryCurrent,
        ) + COMPARTMENT_TEMPERATURES.zip(BALANCING_BYTES).flatMap { listOf(it.first, it.second) }

        val PHASE_CURRENTS = listOf(Sid.Phase1currentRMS, Sid.Phase2CurrentRMS, Sid.Phase3CurrentRMS)
        val PHASE_VOLTAGES = listOf(Sid.PhaseVoltage1, Sid.PhaseVoltage2, Sid.PhaseVoltage3)
        val INTER_PHASE_VOLTAGES = listOf(Sid.InterPhaseVoltage12, Sid.InterPhaseVoltage23, Sid.InterPhaseVoltage31)
        val EVSE_SIDS = listOf(
            Sid.CCSEVSEStatus, Sid.CCSFailureStatus, Sid.CCSEVReady, Sid.CCSCPLCComStatus, Sid.CCSEVRequestState,
            Sid.CCSEVSEState, Sid.CCSEVSEMaxPower, Sid.CCSEVSEPowerLimitReached, Sid.CCSEVSEMaxVoltage,
            Sid.CCSEVSEPresentVoltage, Sid.CCSEVSEVoltageLimitReaced, Sid.CCSEVSEMaxCurrent, Sid.CCSEVSEPresentCurrent,
            Sid.CCSEVSECurrentLimitReached,
        )

        /** Polled as often as their frames come; phase voltages only on a ZOE phase 1, none on a Spring. */
        fun chargerSids(car: Car): List<String> = buildList {
            add(Sid.MainsCurrentType)
            addAll(PHASE_CURRENTS)
            if (car != Car.ZOE_PH2 && car != Car.SPRING) addAll(PHASE_VOLTAGES)
            // the Spring charger reports no phase voltages
            if (car != Car.SPRING) addAll(INTER_PHASE_VOLTAGES)
            add(Sid.MainsActivePower)
            add(Sid.GroundResistance)
            add(Sid.SupervisorState)
            add(Sid.CompletionStatus)
            if (car == Car.ZOE_PH2) addAll(EVSE_SIDS)
        }

        private fun values(v: Map<String, Double>) = ChargingTechValues(
            plugConnected = v[Sid.PlugConnected],
            acPilot = v[Sid.ACPilot],
            availableChargingPower = v[Sid.AvailableChargingPower],
            userSoc = v[Sid.UserSoC],
            realSoc = v[Sid.RealSoC],
            maxCharge = v[Sid.MaxCharge],
            availableEnergy = v[Sid.AvailableEnergy],
            batteryCurrent = v[Sid.TractionBatteryCurrent],
            batteryVoltage = v[Sid.TractionBatteryVoltage],
            stateOfHealth = v[Sid.SOH],
            hvKilometers = v[Sid.HvKilometers],
            rangeEstimate = v[Sid.RangeEstimate],
            compartmentTemperatures = COMPARTMENT_TEMPERATURES.map { v[it] },
            balancingBytes = BALANCING_BYTES.map { v[it] },
            mainsCurrentType = v[Sid.MainsCurrentType],
            phaseCurrents = PHASE_CURRENTS.map { v[it] },
            phaseVoltages = PHASE_VOLTAGES.map { v[it] },
            interPhaseVoltages = INTER_PHASE_VOLTAGES.map { v[it] },
            mainsActivePower = v[Sid.MainsActivePower],
            groundResistance = v[Sid.GroundResistance],
            supervisorState = v[Sid.SupervisorState],
            completionStatus = v[Sid.CompletionStatus],
            evse = EvseValues(
                status = v[Sid.CCSEVSEStatus],
                failureStatus = v[Sid.CCSFailureStatus],
                evReady = v[Sid.CCSEVReady],
                cplcComStatus = v[Sid.CCSCPLCComStatus],
                evRequestState = v[Sid.CCSEVRequestState],
                state = v[Sid.CCSEVSEState],
                maxPower = v[Sid.CCSEVSEMaxPower],
                powerLimitReached = v[Sid.CCSEVSEPowerLimitReached],
                maxVoltage = v[Sid.CCSEVSEMaxVoltage],
                presentVoltage = v[Sid.CCSEVSEPresentVoltage],
                voltageLimitReached = v[Sid.CCSEVSEVoltageLimitReaced],
                maxCurrent = v[Sid.CCSEVSEMaxCurrent],
                presentCurrent = v[Sid.CCSEVSEPresentCurrent],
                currentLimitReached = v[Sid.CCSEVSECurrentLimitReached],
            ),
        )
    }
}
