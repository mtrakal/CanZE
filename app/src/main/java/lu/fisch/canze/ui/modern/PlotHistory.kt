package lu.fisch.canze.ui.modern

/** Points of a live plot: (time in ms, value), oldest first. */
typealias PlotPoints = List<Pair<Long, Double>>

/** No two points of a live plot closer than this (fields update many times a second). */
const val PLOT_MIN_STEP_MS = 1_000L

/**
 * [previous] plus [value] at [now] when it is a number; within [PLOT_MIN_STEP_MS] of the last point
 * that point takes the new value (keeping its time). Points older than [windowMs] drop out.
 */
fun appendPoint(previous: PlotPoints, value: Double?, now: Long, windowMs: Long): PlotPoints {
    val recent = previous.filter { now - it.first <= windowMs }
    val number = value?.takeIf { it.isFinite() } ?: return recent
    val last = recent.lastOrNull()
    return if (last != null && now - last.first < PLOT_MIN_STEP_MS) {
        recent.dropLast(1) + (last.first to number)
    } else {
        recent + (now to number)
    }
}
