package lu.fisch.canze.ui.modern

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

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

/**
 * [stored] points (wall clock time) older than the first of [current], within [windowMs] before
 * [now] and thinned to one per [PLOT_MIN_STEP_MS], followed by [current]: a live plot that starts
 * with the history the app kept.
 */
fun withStored(current: PlotPoints, stored: PlotPoints, now: Long, windowMs: Long): PlotPoints {
    val first = current.firstOrNull()?.first ?: Long.MAX_VALUE
    val older = ArrayList<Pair<Long, Double>>()
    for (point in stored) {
        if (point.first >= first || now - point.first > windowMs || !point.second.isFinite()) continue
        val last = older.lastOrNull()
        if (last != null && point.first - last.first < PLOT_MIN_STEP_MS) older[older.lastIndex] = last.first to point.second else older += point
    }
    return older + current
}

/** As `scan`, but the first state comes from [start] on [io] (it reads the stored history). */
fun <S, V> Flow<V>.scanFrom(io: CoroutineDispatcher, start: () -> S, fold: (S, V) -> S): Flow<S> = flow {
    var state = withContext(io) { start() }
    emit(state)
    collect { value ->
        state = fold(state, value)
        emit(state)
    }
}
