package lu.fisch.canze.domain.driving.eco

import kotlin.math.exp

/** The band of the smoothed power, and the smoothed power itself (kW, positive = discharging); null when [EcoState.NEUTRAL]. */
data class EcoSample(val state: EcoState, val smoothedKw: Double?)

/**
 * Smooths the battery power and sorts it into an [EcoState] band.
 *
 * The mean is exponential over the real sample times (time constant [timeConstantMs]); the band
 * changes with hysteresis (see [EcoThresholds.HYSTERESIS_KW] and the REGEN limits), so the colour
 * does not flicker. A missing sample (null, NaN, infinite) is ignored: the state and the mean stay,
 * and the time of the last valid sample does not move. Only when no valid sample has come for more
 * than [staleAfterMs] (checked by [update] and [tick]) the tracker goes NEUTRAL, and the next valid
 * sample seeds the mean with itself. Times are passed in, so the tracker is a pure function of its
 * inputs. Not thread-safe.
 */
class EcoTracker(thresholds: EcoThresholds = EcoThresholds.DEFAULT, val timeConstantMs: Long = 4_000L, val staleAfterMs: Long = 5_000L) {
    /** The limits the bands are sorted by, stored coerced; a change applies from the next sample on, the mean is kept. */
    var thresholds: EcoThresholds = thresholds.coerced()
        set(value) {
            field = value.coerced()
        }

    private var smoothedKw: Double? = null
    private var lastSampleMs = 0L
    private var state = EcoState.NEUTRAL

    /** Adds the power [powerKw] (null when the car has no data) measured at [nowMs]; a missing value is ignored. */
    fun update(powerKw: Double?, nowMs: Long): EcoSample {
        if (powerKw == null || !powerKw.isFinite()) return tick(nowMs)
        val previous = smoothedKw
        if (previous == null || isStale(nowMs)) {
            smoothedKw = powerKw
            state = classify(powerKw)
        } else {
            val dtMs = (nowMs - lastSampleMs).coerceAtLeast(0L)
            val alpha = 1.0 - exp(-dtMs.toDouble() / timeConstantMs)
            val mean = previous + alpha * (powerKw - previous)
            smoothedKw = mean
            state = next(state, mean)
        }
        lastSampleMs = nowMs
        return sample()
    }

    /** The current sample at [nowMs] without a new power value: NEUTRAL once the last sample is stale. */
    fun tick(nowMs: Long): EcoSample {
        if (smoothedKw != null && isStale(nowMs)) reset()
        return sample()
    }

    /** Forgets the mean: NEUTRAL until the next valid sample. */
    fun reset() {
        smoothedKw = null
        state = EcoState.NEUTRAL
    }

    private fun isStale(nowMs: Long): Boolean = nowMs - lastSampleMs > staleAfterMs

    private fun sample(): EcoSample = EcoSample(state, smoothedKw)

    /** The band of a first sample: the plain limits, no hysteresis. */
    private fun classify(kw: Double): EcoState = when {
        kw < EcoThresholds.REGEN_ENTER_KW -> EcoState.REGEN
        kw < thresholds.ecoLimitKw -> EcoState.ECO
        kw < thresholds.highLimitKw -> EcoState.NORMAL
        else -> EcoState.HIGH
    }

    /** The band after the mean [kw] from [current] (not NEUTRAL); a jump over several bands moves several steps. */
    private fun next(current: EcoState, kw: Double): EcoState {
        var band = current
        var target = upOf(band, kw) ?: downOf(band, kw)
        while (target != null) {
            band = target
            target = upOf(band, kw) ?: downOf(band, kw)
        }
        return band
    }

    /** The band above [state] when [kw] has crossed its upper edge, else null. */
    private fun upOf(state: EcoState, kw: Double): EcoState? {
        val eco = thresholds.ecoLimitKw
        val high = thresholds.highLimitKw
        return when (state) {
            EcoState.REGEN -> EcoState.ECO.takeIf { kw > EcoThresholds.REGEN_LEAVE_KW }
            EcoState.ECO -> EcoState.NORMAL.takeIf { kw >= eco + EcoThresholds.HYSTERESIS_KW }
            EcoState.NORMAL -> EcoState.HIGH.takeIf { kw >= high + EcoThresholds.HYSTERESIS_KW }
            EcoState.NEUTRAL, EcoState.HIGH -> null
        }
    }

    /** The band below [state] when [kw] has crossed its lower edge, else null. */
    private fun downOf(state: EcoState, kw: Double): EcoState? {
        val eco = thresholds.ecoLimitKw
        val high = thresholds.highLimitKw
        return when (state) {
            EcoState.ECO -> EcoState.REGEN.takeIf { kw < EcoThresholds.REGEN_ENTER_KW }
            EcoState.NORMAL -> EcoState.ECO.takeIf { kw < eco - EcoThresholds.HYSTERESIS_KW }
            EcoState.HIGH -> EcoState.NORMAL.takeIf { kw < high - EcoThresholds.HYSTERESIS_KW }
            EcoState.NEUTRAL, EcoState.REGEN -> null
        }
    }
}
