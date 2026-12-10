package lu.fisch.canze.domain.charging

import androidx.compose.runtime.Immutable

/**
 * What the technical charging screen shows. A value is NaN while the car has not sent it, null when
 * the screen does not poll it on this car (the screen then keeps its "-").
 * Lists, enum-like values (plug, states) are the raw numbers; the screen looks them up in its string lists.
 */
@Immutable
data class ChargingTechValues(
    val plugConnected: Double? = null,
    /** Pilot current, A. */
    val acPilot: Double? = null,
    /** kW. */
    val availableChargingPower: Double? = null,
    /** %. */
    val userSoc: Double? = null,
    val realSoc: Double? = null,
    /** Max battery charge / regen, kW. */
    val maxCharge: Double? = null,
    /** kWh. */
    val availableEnergy: Double? = null,
    /** A. */
    val batteryCurrent: Double? = null,
    /** V. */
    val batteryVoltage: Double? = null,
    val stateOfHealth: Double? = null,
    /** Battery odometer, km. */
    val hvKilometers: Double? = null,
    /** km; 1023 or more is "no estimate". */
    val rangeEstimate: Double? = null,
    /** 12 battery compartments, °C. */
    val compartmentTemperatures: List<Double?> = List(COMPARTMENTS) { null },
    /** 12 balancing bytes (one per compartment). */
    val balancingBytes: List<Double?> = List(COMPARTMENTS) { null },
    val mainsCurrentType: Double? = null,
    /** Phase 1, 2, 3, A. */
    val phaseCurrents: List<Double?> = List(PHASES) { null },
    /** Phase 1, 2, 3, V. */
    val phaseVoltages: List<Double?> = List(PHASES) { null },
    /** 1-2, 2-3, 3-1, V. */
    val interPhaseVoltages: List<Double?> = List(PHASES) { null },
    /** W. */
    val mainsActivePower: Double? = null,
    /** Ω. */
    val groundResistance: Double? = null,
    val supervisorState: Double? = null,
    val completionStatus: Double? = null,
    /** The CCS (DC) charging station, ZOE phase 2 only. */
    val evse: EvseValues = EvseValues(),
) {
    companion object {
        const val COMPARTMENTS = 12
        const val PHASES = 3
    }
}

/** The CCS station values (`tableLayoutEVSE`), all null on cars other than the ZOE phase 2. */
data class EvseValues(
    val status: Double? = null,
    val failureStatus: Double? = null,
    val evReady: Double? = null,
    val cplcComStatus: Double? = null,
    val evRequestState: Double? = null,
    val state: Double? = null,
    val maxPower: Double? = null,
    val powerLimitReached: Double? = null,
    val maxVoltage: Double? = null,
    val presentVoltage: Double? = null,
    val voltageLimitReached: Double? = null,
    val maxCurrent: Double? = null,
    val presentCurrent: Double? = null,
    val currentLimitReached: Double? = null,
)
