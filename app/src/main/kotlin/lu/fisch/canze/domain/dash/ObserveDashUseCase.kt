package lu.fisch.canze.domain.dash

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import lu.fisch.canze.domain.obd.ObdRepository

/** What the dash shows. A value is NaN while the car has not sent it yet. */
@Immutable
data class DashValues(
    /** Wheel torque requested by the driver (accelerating), Nm. */
    val positiveTorque: Double,
    /** Wheel torque braking (motor and friction brakes), Nm. */
    val negativeTorque: Double,
    /** Total potential resistive wheel torque (the most the motor could brake), Nm, negative. */
    val potentialResistiveTorque: Double,
    /** The four tachos: power (kW), range delta (km), speed (km/h), consumption (kWh/100 km). */
    val power: Double,
    val rangeDelta: Double,
    val speed: Double,
    val consumption: Double,
)

/**
 * The dash (`DashActivity` + `activity_dash.xml`): the torque fields of the activity at its
 * intervals, the tachos (no interval in the layout) at the frame rate.
 */
class ObserveDashUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<DashValues> = combine(
        obd.observe(listOf(POTENTIAL_RESISTIVE_TORQUE), INTERVAL_POTENTIAL_RESISTIVE_TORQUE),
        obd.observe(listOf(POSITIVE_TORQUE, NEGATIVE_TORQUE), ObdRepository.INTERVAL_FRAME_RATE),
        obd.observe(TACHOS, ObdRepository.INTERVAL_FRAME_RATE),
    ) { resistive, torque, tachos ->
        DashValues(
            positiveTorque = torque[POSITIVE_TORQUE] ?: Double.NaN,
            negativeTorque = torque[NEGATIVE_TORQUE] ?: Double.NaN,
            potentialResistiveTorque = resistive[POTENTIAL_RESISTIVE_TORQUE] ?: Double.NaN,
            power = tachos[POWER] ?: Double.NaN,
            rangeDelta = tachos[RANGE_DELTA] ?: Double.NaN,
            speed = tachos[SPEED] ?: Double.NaN,
            consumption = tachos[CONSUMPTION] ?: Double.NaN,
        )
    }

    companion object {
        const val POTENTIAL_RESISTIVE_TORQUE = "1f8.16"
        const val POSITIVE_TORQUE = "800.610b.24"
        const val NEGATIVE_TORQUE = "800.610c.24"
        const val POWER = "800.6109.24"
        const val RANGE_DELTA = "800.6107.24"
        const val SPEED = "5d7.0"
        const val CONSUMPTION = "800.6104.24"
        val TACHOS = listOf(POWER, RANGE_DELTA, SPEED, CONSUMPTION)

        const val INTERVAL_POTENTIAL_RESISTIVE_TORQUE = 7_200
    }
}
