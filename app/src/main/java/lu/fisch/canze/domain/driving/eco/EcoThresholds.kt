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

    companion object {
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
