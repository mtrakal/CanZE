package lu.fisch.canze.domain.reports

import androidx.compose.runtime.Immutable
import kotlin.math.abs

/*
 * One-shot read-only service reports (after zoeweb's service screen). A value is NaN when the car did
 * not send it. The verdicts are rules of thumb, not a diagnosis.
 */

/** How the state of health of the HV battery looks. */
enum class SohVerdict { GOOD, FAIR, DEGRADED, UNKNOWN }

/** How far apart the cell voltages are. */
enum class SpreadVerdict { EXCELLENT, ACCEPTABLE, HIGH, UNKNOWN }

/** What the 12 V voltage says about the 12 V battery and the DC-DC converter. */
enum class AuxVerdict { CHARGING, RESTING_OK, LOW, CRITICAL, UNKNOWN }

/** How the cluster odometer compares to the mileage of the EVC. */
enum class OdometerVerdict { AGREE, MILES_AS_KM, KM_AS_MILES, CLUSTER_HIGHER, CLUSTER_LOWER, UNKNOWN }

/** The HV battery health report: SOH, cell statistics, balancing and lifetime counters. */
@Immutable
data class BatteryReport(
    val stateOfHealth: Double,
    val realSoc: Double,
    val packVoltage: Double,
    /** The cell voltages that were read (V), cells without a value left out. */
    val cells: List<Double>,
    val cellCount: Int,
    val balancingCells: Int,
    val maxChargePower: Double,
    val averageTemperature: Double,
    val batteryKm: Double,
    val lifetimeKwh: Double,
    val fullCharges: Double,
    val partialCharges: Double,
    /** Empty when the car did not send one. */
    val serial: String,
) {
    val cellMin: Double get() = cells.minOrNull() ?: Double.NaN
    val cellMax: Double get() = cells.maxOrNull() ?: Double.NaN

    /** Highest minus lowest cell voltage, mV. */
    val spreadMv: Double get() = if (cells.isEmpty()) Double.NaN else (cellMax - cellMin) * MV_PER_V

    val sohVerdict: SohVerdict
        get() = when {
            stateOfHealth.isNaN() || stateOfHealth <= 0 -> SohVerdict.UNKNOWN
            stateOfHealth >= SOH_GOOD -> SohVerdict.GOOD
            stateOfHealth >= SOH_FAIR -> SohVerdict.FAIR
            else -> SohVerdict.DEGRADED
        }

    val spreadVerdict: SpreadVerdict
        get() = when {
            spreadMv.isNaN() -> SpreadVerdict.UNKNOWN
            spreadMv < SPREAD_EXCELLENT_MV -> SpreadVerdict.EXCELLENT
            spreadMv < SPREAD_ACCEPTABLE_MV -> SpreadVerdict.ACCEPTABLE
            else -> SpreadVerdict.HIGH
        }

    companion object {
        const val SOH_GOOD = 90.0
        const val SOH_FAIR = 80.0
        const val SPREAD_EXCELLENT_MV = 30.0
        const val SPREAD_ACCEPTABLE_MV = 60.0
        private const val MV_PER_V = 1000.0
    }
}

/** The 12 V battery and DC-DC converter check. */
@Immutable
data class AuxReport(
    val voltage: Double,
    val dcDcVoltage: Double,
    val dcDcCurrent: Double,
    /** DC-DC load, %. */
    val dcDcLoad: Double,
    val voltageSetpoint: Double,
) {
    val verdict: AuxVerdict
        get() = when {
            voltage.isNaN() -> AuxVerdict.UNKNOWN
            voltage >= CHARGING_V -> AuxVerdict.CHARGING
            voltage >= RESTING_OK_V -> AuxVerdict.RESTING_OK
            voltage >= LOW_V -> AuxVerdict.LOW
            else -> AuxVerdict.CRITICAL
        }

    companion object {
        const val CHARGING_V = 13.2
        const val RESTING_OK_V = 12.4
        const val LOW_V = 11.8
    }
}

/** The mileage the EVC, the cluster and the battery controller keep. */
@Immutable
data class OdometerReport(
    /** The authoritative mileage, km. */
    val evcKm: Double,
    /** What the cluster counts, km. */
    val clusterKm: Double,
    /** Distance unit of the cluster: 0 km, 16 miles, NaN unknown. */
    val unit: Double,
    val batteryKm: Double,
    val beforeAbsToClusterKm: Double,
    val beforeClusterToAbsKm: Double,
) {
    val difference: Double get() = clusterKm - evcKm

    val miles: Boolean? get() = when (unit) {
        UNIT_KM -> false
        UNIT_MILES -> true
        else -> null
    }

    val verdict: OdometerVerdict
        get() {
            if (evcKm.isNaN() || clusterKm.isNaN() || evcKm <= 0) return OdometerVerdict.UNKNOWN
            val ratio = clusterKm / evcKm
            return when {
                abs(difference) < SAME_KM -> OdometerVerdict.AGREE
                ratio > MILES_AS_KM_MIN && ratio < MILES_AS_KM_MAX -> OdometerVerdict.MILES_AS_KM
                ratio > KM_AS_MILES_MIN && ratio < KM_AS_MILES_MAX -> OdometerVerdict.KM_AS_MILES
                difference > 0 -> OdometerVerdict.CLUSTER_HIGHER
                else -> OdometerVerdict.CLUSTER_LOWER
            }
        }

    companion object {
        const val UNIT_KM = 0.0
        const val UNIT_MILES = 16.0

        /** Counters closer than this agree. */
        const val SAME_KM = 150.0
        private const val MILES_AS_KM_MIN = 1.55
        private const val MILES_AS_KM_MAX = 1.67
        private const val KM_AS_MILES_MIN = 0.60
        private const val KM_AS_MILES_MAX = 0.645
    }
}
