package lu.fisch.canze.domain.fieldtest

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.obd.FieldCatalog
import lu.fisch.canze.domain.obd.FieldInfo
import lu.fisch.canze.domain.obd.ObdRepository

/** One field of the field test: its description and value (null: none came yet). */
data class FieldTestValue(val sid: String, val info: FieldInfo?, val value: Double? = null)

/** `FieldTestActivity`: four experimental fields, polled as often as their frames come. */
class ObserveFieldTestUseCase(private val obd: ObdRepository, private val catalog: FieldCatalog) {

    /** The fields without values. */
    fun fields(): List<FieldTestValue> = FIELDS.map { FieldTestValue(it, catalog.info(it)) }

    operator fun invoke(): Flow<List<FieldTestValue>> {
        val fields = fields()
        return obd.observe(FIELDS, ObdRepository.INTERVAL_FRAME_RATE).map { values ->
            fields.map { it.copy(value = values[it.sid]) }
        }
    }

    companion object {
        /** PEBTorque: total torque, positive or negative, on the motor axle (shown scaled to the wheels). */
        const val PEB_TORQUE = "77e.623025.24"

        /** Minimum effective torque that can be requested to the electrical motor (negative; scaled to the wheels). */
        const val MIN_EFFECTIVE_TORQUE = "7ec.622247.24"

        /** Pedal. */
        const val PEDAL = "7ec.62202e.24"

        /** Total hydraulic brake wheels torque request. */
        const val HYDRAULIC_BRAKE_TORQUE = "7bc.624b7d.28"

        val FIELDS = listOf(PEB_TORQUE, MIN_EFFECTIVE_TORQUE, PEDAL, HYDRAULIC_BRAKE_TORQUE)

        /** The motor torque fields that the bar shows as wheel torque (× `CarInfo.REDUCTION`). */
        val MOTOR_TORQUES = setOf(PEB_TORQUE, MIN_EFFECTIVE_TORQUE)
    }
}
