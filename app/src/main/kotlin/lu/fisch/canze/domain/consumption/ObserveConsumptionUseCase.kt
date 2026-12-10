package lu.fisch.canze.domain.consumption

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import lu.fisch.canze.domain.obd.ObdRepository

/** The torques and the instant consumption of the consumption screen. NaN while the car has not sent a value. */
@Immutable
data class ConsumptionValues(
    /** Wheel torque requested by the driver (accelerating), Nm. */
    val positiveTorque: Double,
    /** Wheel torque braking, Nm. */
    val negativeTorque: Double,
    /** Total potential resistive wheel torque (the most the motor could brake), Nm, negative. */
    val potentialResistiveTorque: Double,
    /** Instant consumption, kWh/100 km (kWh/100 mi in miles mode). */
    val instantConsumption: Double,
)

/**
 * The fields of `ConsumptionActivity` at its intervals: the torques and the instant consumption at
 * the frame rate, the potential resistive torque every 7.2 s. The time plots of the layouts poll
 * their own fields (they differ per layout).
 */
class ObserveConsumptionUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<ConsumptionValues> = combine(
        obd.observe(FRAME_RATE_FIELDS, ObdRepository.INTERVAL_FRAME_RATE),
        obd.observe(listOf(POTENTIAL_RESISTIVE_TORQUE), INTERVAL_POTENTIAL_RESISTIVE_TORQUE),
    ) { fast, resistive ->
        ConsumptionValues(
            positiveTorque = fast[POSITIVE_TORQUE] ?: Double.NaN,
            negativeTorque = fast[NEGATIVE_TORQUE] ?: Double.NaN,
            potentialResistiveTorque = resistive[POTENTIAL_RESISTIVE_TORQUE] ?: Double.NaN,
            instantConsumption = fast[INSTANT_CONSUMPTION] ?: Double.NaN,
        )
    }

    companion object {
        const val POSITIVE_TORQUE = "800.610b.24"
        const val NEGATIVE_TORQUE = "800.610c.24"
        const val POTENTIAL_RESISTIVE_TORQUE = "1f8.16"
        const val INSTANT_CONSUMPTION = "800.6100.24"
        val FRAME_RATE_FIELDS = listOf(POSITIVE_TORQUE, NEGATIVE_TORQUE, INSTANT_CONSUMPTION)

        const val INTERVAL_POTENTIAL_RESISTIVE_TORQUE = 7_200
    }
}
