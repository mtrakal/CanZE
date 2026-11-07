package lu.fisch.canze.ui.components

/**
 * The colours the heatmap and charging screens derive from `?attr/colorButtonNormal`
 * (`CanzeColors.button`), as ARGB ints, computed exactly as the old activities did.
 */
object ButtonShades {
    private const val RED_MASK = 0xff0000
    private const val DARK_RED_LIMIT = 0xa00000
    private const val MAX_DELTA = 62
    private const val RED_TICK = 0x010000
    private const val BLUE_TICK = 0x000001
    private const val GREEN_BLUE_TICK = 0x000101
    private const val RED_GREEN_TICK = 0x010100
    private const val ALARM_RED = 0x200000
    private const val ALARM_GREEN_BLUE = 0x002020

    /** A dark theme has a button colour with a red part of at most 0xA0. */
    fun isDark(base: Int): Boolean = (base and RED_MASK) <= DARK_RED_LIMIT

    /**
     * `makeColor` of the heatmaps: [delta] (clamped to ±62) ticks warmer (above the mean) or colder
     * (below): the dark theme adds red or blue, the light theme takes away green+blue or red+green.
     */
    fun heat(base: Int, delta: Int): Int {
        val d = delta.coerceIn(-MAX_DELTA, MAX_DELTA)
        return if (isDark(base)) {
            if (d > 0) base + d * RED_TICK else base - d * BLUE_TICK
        } else {
            if (d > 0) base - d * GREEN_BLUE_TICK else base + d * RED_GREEN_TICK
        }
    }

    /** The alarm background of `ChargingActivity`: more red in the dark theme, less green and blue in the light one. */
    fun alarm(base: Int): Int = if (isDark(base)) base + ALARM_RED else base - ALARM_GREEN_BLUE
}
