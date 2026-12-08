package lu.fisch.canze.domain.braking

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import lu.fisch.canze.domain.obd.ObdRepository

/** The wheel torques of the braking screen (Nm, NaN while a field has no value). */
data class BrakingTorques(
    /** Total potential resistive wheels torque: negative, the most the motor can brake. */
    val potentialResistive: Double = Double.NaN,
    /** Friction (hydraulic) brake torque. */
    val friction: Double = Double.NaN,
    /** Electrical (regenerative) brake torque. */
    val electrical: Double = Double.NaN,
)

/** The fields of `BrakingActivity`, polled as often as their frames come (as `addField(sid)`). */
class ObserveBrakingUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<BrakingTorques> = obd.observe(FIELDS, ObdRepository.INTERVAL_FRAME_RATE).map {
        BrakingTorques(
            potentialResistive = it[TOTAL_POTENTIAL_RESISTIVE_WHEELS_TORQUE] ?: Double.NaN,
            friction = it[FRICTION_TORQUE] ?: Double.NaN,
            electrical = it[ELEC_BRAKE_TORQUE] ?: Double.NaN,
        )
    }

    companion object {
        /** `Sid.TotalPotentialResistiveWheelsTorque`. */
        const val TOTAL_POTENTIAL_RESISTIVE_WHEELS_TORQUE = "1f8.16"

        /** `Sid.FrictionTorque`. */
        const val FRICTION_TORQUE = "800.6101.24"

        /** `Sid.ElecBrakeTorque`. */
        const val ELEC_BRAKE_TORQUE = "800.610a.24"

        /** In the order `BrakingActivity.initListeners` added them. */
        val FIELDS = listOf(TOTAL_POTENTIAL_RESISTIVE_WHEELS_TORQUE, FRICTION_TORQUE, ELEC_BRAKE_TORQUE)
    }
}
