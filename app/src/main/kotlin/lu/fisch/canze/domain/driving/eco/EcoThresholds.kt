package lu.fisch.canze.domain.driving.eco

/**
 * The battery power limits (kW) between the [EcoState] bands: below [ecoLimitKw] is ECO, from
 * [highLimitKw] on is HIGH. Stored by the user and read through [coerced].
 */
data class EcoThresholds(val ecoLimitKw: Int = 15, val highLimitKw: Int = 40) {

    /**
     * The limits with the rules applied: ECO into [ECO_RANGE], HIGH into [HIGH_RANGE]; and ECO below
     * HIGH, by moving HIGH up to ECO + 5 (at most 80), or ECO down to HIGH - 5 if that is not enough.
     */
    fun coerced(): EcoThresholds {
        var eco = ecoLimitKw.coerceIn(ECO_RANGE)
        var high = highLimitKw.coerceIn(HIGH_RANGE)
        if (eco >= high) high = minOf(eco + MIN_GAP_KW, HIGH_RANGE.last)
        if (eco >= high) eco = high - MIN_GAP_KW
        return EcoThresholds(eco, high)
    }

    /**
     * The driving dynamics of the smoothed power [kw] on the colour scale of the driving header:
     * 0 (green) up to the ECO limit, regeneration included; 1 (blue) halfway to the HIGH limit;
     * 2 (yellow) at the HIGH limit; 3 (purple) from [PURPLE_FACTOR] times the HIGH limit on. Linear
     * between the stops, so the colour blends; the limits are read [coerced].
     */
    fun dynamicsOf(kw: Double): Float {
        val limits = coerced()
        val green = limits.ecoLimitKw.toDouble()
        val yellow = limits.highLimitKw.toDouble()
        val blue = (green + yellow) / 2
        val purple = yellow * PURPLE_FACTOR
        val value = when {
            kw.isNaN() || kw <= green -> 0.0
            kw < blue -> (kw - green) / (blue - green)
            kw < yellow -> 1 + (kw - blue) / (yellow - blue)
            kw < purple -> 2 + (kw - yellow) / (purple - yellow)
            else -> DYNAMICS_MAX.toDouble()
        }
        return value.toFloat()
    }

    companion object {
        /** The top of [dynamicsOf]: purple. */
        const val DYNAMICS_MAX = 3f

        /** Purple from this multiple of the HIGH limit on. */
        const val PURPLE_FACTOR = 1.5

        val ECO_RANGE = 5..30
        val HIGH_RANGE = 20..80

        /** The least distance between the two limits after [coerced]. */
        private const val MIN_GAP_KW = 5

        /** The band edges move by this much back from the limit: a hysteresis against flicker. */
        const val HYSTERESIS_KW = 2.0

        /** REGEN is entered below this power and left above [REGEN_LEAVE_KW]. */
        const val REGEN_ENTER_KW = -1.0
        const val REGEN_LEAVE_KW = 1.0

        val DEFAULT = EcoThresholds()
    }
}
