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
     * The driving dynamics of the smoothed power [kw] on the colour scale of the driving header,
     * blue being kept for charging the battery, as on the ZOE dashboard:
     * 0 (blue) from [REGEN_BLUE_KW] of regeneration on; 1 (green, [ECO_LEVEL]) from [REGEN_ENTER_KW]
     * up to the ECO limit; 2 (yellow) halfway to the HIGH limit; 3 (red) at the HIGH limit;
     * 4 (purple) from [PURPLE_FACTOR] times the HIGH limit on. Linear between the stops, so the
     * colour blends; the limits are read [coerced]. No value (NaN) is green.
     */
    fun dynamicsOf(kw: Double): Float {
        val limits = coerced()
        val green = limits.ecoLimitKw.toDouble()
        val red = limits.highLimitKw.toDouble()
        val yellow = (green + red) / 2
        val purple = red * PURPLE_FACTOR
        val value = when {
            kw.isNaN() -> ECO_LEVEL.toDouble()
            kw <= -REGEN_BLUE_KW -> 0.0
            kw < REGEN_ENTER_KW -> (kw + REGEN_BLUE_KW) / (REGEN_ENTER_KW + REGEN_BLUE_KW)
            kw <= green -> ECO_LEVEL.toDouble()
            kw < yellow -> 1 + (kw - green) / (yellow - green)
            kw < red -> 2 + (kw - yellow) / (red - yellow)
            kw < purple -> 3 + (kw - red) / (purple - red)
            else -> DYNAMICS_MAX.toDouble()
        }
        return value.toFloat()
    }

    companion object {
        /** The top of [dynamicsOf]: purple. */
        const val DYNAMICS_MAX = 4f

        /** Green on the scale of [dynamicsOf]: no regeneration, up to the ECO limit. */
        const val ECO_LEVEL = 1f

        /** Fully blue on the scale of [dynamicsOf] from this much regeneration (kW) on. */
        const val REGEN_BLUE_KW = 10.0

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
