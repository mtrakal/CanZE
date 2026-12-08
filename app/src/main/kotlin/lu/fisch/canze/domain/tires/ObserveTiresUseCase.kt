package lu.fisch.canze.domain.tires

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import lu.fisch.canze.domain.obd.ObdRepository

/**
 * The fields of `TiresActivity.initListeners` at its intervals (TPMS state every second, the rest
 * every 6 s). As the activity, a value without data (NaN) keeps the last one.
 */
class ObserveTiresUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<TiresStatus> = combine(
        obd.observe(listOf(TPMS_STATE), INTERVAL_TPMS_STATE),
        obd.observe(listOf(MISADAPTION) + STATE_SIDS.values + PRESSURE_SIDS.values, INTERVAL_TIRES),
    ) { state, tires -> state + tires }
        .runningFold(Pair(TiresStatus(), emptyMap<String, Double>())) { (status, previous), values ->
            update(status, previous, values) to values
        }
        .map { (status, _) -> status }

    companion object {
        const val TPMS_STATE = "765.6171.16"
        const val MISADAPTION = "673.0"
        val STATE_SIDS = mapOf(
            Wheel.FRONT_LEFT to "673.11",
            Wheel.FRONT_RIGHT to "673.8",
            Wheel.REAR_LEFT to "673.5",
            Wheel.REAR_RIGHT to "673.2",
        )
        val PRESSURE_SIDS = mapOf(
            Wheel.FRONT_LEFT to "673.40",
            Wheel.FRONT_RIGHT to "673.32",
            Wheel.REAR_LEFT to "673.24",
            Wheel.REAR_RIGHT to "673.16",
        )

        const val INTERVAL_TPMS_STATE = 1000
        const val INTERVAL_TIRES = 6000

        /** State codes the screen knows (`list_TireStatus`); others are ignored, as the activity did. */
        val STATE_CODES = 0..6

        /** OK / not OK (the activity crashed on other values). */
        val MISADAPTION_CODES = 0..1

        /** The values of [values] that are numbers, the SID of the last one that changed since [previous]. */
        fun update(status: TiresStatus, previous: Map<String, Double>, values: Map<String, Double>): TiresStatus {
            fun value(sid: String): Int? = values[sid]?.takeUnless { it.isNaN() }?.toInt()
            val changed = values.entries.lastOrNull { (sid, value) -> !value.isNaN() && previous[sid] != value }?.key
            return TiresStatus(
                tpmsState = value(TPMS_STATE) ?: status.tpmsState,
                misadaption = value(MISADAPTION)?.takeIf { it in MISADAPTION_CODES } ?: status.misadaption,
                states = status.states + STATE_SIDS.mapNotNull { (wheel, sid) -> value(sid)?.takeIf { it in STATE_CODES }?.let { wheel to it } },
                pressures = status.pressures + PRESSURE_SIDS.mapNotNull { (wheel, sid) -> value(sid)?.let { wheel to it } },
                lastUpdatedSid = changed ?: status.lastUpdatedSid,
            )
        }
    }
}
