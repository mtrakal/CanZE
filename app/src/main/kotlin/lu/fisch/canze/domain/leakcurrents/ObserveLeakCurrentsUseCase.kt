package lu.fisch.canze.domain.leakcurrents

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import lu.fisch.canze.domain.obd.ObdRepository

/** The leak currents of the charger (BCB), mA. A value is NaN while the car has not sent it yet. */
@Immutable
data class LeakCurrents(val dc: Double, val lowFrequency: Double, val highFrequency: Double, val extraHighFrequency: Double)

/**
 * The leak currents (`activity_leak_currents.xml`, no widget intervals: polled at the frame rate),
 * while the BCB is kept awake as `LeakCurrentsActivity` did: its tester session once, then the
 * tester present every 1.5 s.
 */
class ObserveLeakCurrentsUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<LeakCurrents> = combine(
        obd.observe(listOf(TESTER_INIT), INTERVAL_ONCE),
        obd.observe(listOf(TESTER_AWAKE), INTERVAL_TESTER_AWAKE),
        obd.observe(CURRENTS, ObdRepository.INTERVAL_FRAME_RATE),
    ) { _, _, currents ->
        LeakCurrents(
            dc = currents[DC] ?: Double.NaN,
            lowFrequency = currents[LOW_FREQUENCY] ?: Double.NaN,
            highFrequency = currents[HIGH_FREQUENCY] ?: Double.NaN,
            extraHighFrequency = currents[EXTRA_HIGH_FREQUENCY] ?: Double.NaN,
        )
    }

    companion object {
        /** BCB tester session and tester present (`Sid.BcbTesterInit` / `BcbTesterAwake`). */
        const val TESTER_INIT = "793.50c0.0"
        const val TESTER_AWAKE = "793.7e01.0"

        const val DC = "793.625057.24"
        const val LOW_FREQUENCY = "793.62505a.24"
        const val HIGH_FREQUENCY = "793.625059.24"
        const val EXTRA_HIGH_FREQUENCY = "793.625058.24"
        val CURRENTS = listOf(DC, LOW_FREQUENCY, HIGH_FREQUENCY, EXTRA_HIGH_FREQUENCY)

        /** Request once, then drop the field (`Device.INTERVAL_ONCE`). */
        const val INTERVAL_ONCE = -2
        const val INTERVAL_TESTER_AWAKE = 1_500
    }
}
