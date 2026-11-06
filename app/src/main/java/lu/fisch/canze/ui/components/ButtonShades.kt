package lu.fisch.canze.ui.components

/**
 * The colours the heatmap and charging screens derive from `?attr/colorButtonNormal`
 * (`CanzeColors.button`), as ARGB ints, computed exactly as the old activities did.
 */
object ButtonShades {
    /** A dark theme has a button colour with a red part of at most 0xA0. */
    fun isDark(base: Int): Boolean = (base and 0xff0000) <= 0xa00000

    /**
     * `makeColor` of the heatmaps: [delta] (clamped to ±62) ticks warmer (above the mean) or colder
     * (below): the dark theme adds red or blue, the light theme takes away green+blue or red+green.
     */
    fun heat(base: Int, delta: Int): Int {
        val d = delta.coerceIn(-62, 62)
        return if (isDark(base)) {
            if (d > 0) base + d * 0x010000 else base - d * 0x000001
        } else {
            if (d > 0) base - d * 0x000101 else base + d * 0x010100
        }
    }

    /** The alarm background of `ChargingActivity`: more red in the dark theme, less green and blue in the light one. */
    fun alarm(base: Int): Int = if (isDark(base)) base + 0x200000 else base - 0x00002020
}
