package lu.fisch.canze.ui.range

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.obd.StoredHistory
import lu.fisch.canze.domain.range.ObserveRangeUseCase
import lu.fisch.canze.domain.range.RangeLossStore
import lu.fisch.canze.domain.range.RangeValues
import lu.fisch.canze.ui.modern.PlotPoints
import lu.fisch.canze.ui.modern.appendPoint
import lu.fisch.canze.ui.modern.scanFrom
import lu.fisch.canze.ui.modern.withStored
import lu.fisch.canze.ui.mvi.MviViewModel

/** `@string/default_Dash`: the text of a value before the first update. */
private const val NO_VALUE = "-"

/** Everything the range screen draws. */
@Immutable
data class RangeState(
    /** "Available range by car" ("-" before the first value). */
    val carRange: String = NO_VALUE,
    /** "Available range by CanZE": worst - average with loss - best. */
    val canzeRange: String,
    /** Position of the loss seek bar (0..[LOSS_PROGRESS_MAX]; the loss is the position - 50 %). */
    val lossProgress: Int,
    /** The text on the seek bar, "10%". */
    val lossText: String,
    val values: RangeValues? = null,
    /** Range and available energy of the last [RangeViewModel.HISTORY_MS] (the modern time plot). */
    val history: RangeHistory = RangeHistory(),
)

/** The last values and the lines of the range plot, [nowMs] the newest time. */
@Immutable
data class RangeHistory(val values: RangeValues? = null, val range: PlotPoints = emptyList(), val energy: PlotPoints = emptyList(), val nowMs: Long = 0L) {
    /** These lines plus [values] at [now]. */
    fun next(values: RangeValues, now: Long) = RangeHistory(
        values = values,
        range = appendPoint(range, values.rangeEstimate, now, RangeViewModel.HISTORY_MS),
        energy = appendPoint(energy, values.availableEnergy, now, RangeViewModel.HISTORY_MS),
        nowMs = now,
    )

    companion object {
        /** The lines of the [history] the app kept, up to [now]. */
        fun stored(history: StoredHistory?, now: Long): RangeHistory {
            val points = history?.of(listOf(ObserveRangeUseCase.RANGE_ESTIMATE, ObserveRangeUseCase.AVAILABLE_ENERGY)).orEmpty()
            return RangeHistory(
                range = withStored(emptyList(), points[ObserveRangeUseCase.RANGE_ESTIMATE].orEmpty(), now, RangeViewModel.HISTORY_MS),
                energy = withStored(emptyList(), points[ObserveRangeUseCase.AVAILABLE_ENERGY].orEmpty(), now, RangeViewModel.HISTORY_MS),
                nowMs = now,
            )
        }
    }
}

sealed interface RangeIntent {
    /** The loss seek bar was moved to [progress]. */
    data class SetLoss(val progress: Int) : RangeIntent
}

/**
 * The range screen (was `RangeActivity`): the car's estimate and CanZE's from the available energy
 * and the average consumptions, with a driving style loss the user sets (stored).
 */
class RangeViewModel(
    observeRange: ObserveRangeUseCase,
    private val lossStore: RangeLossStore,
    clock: () -> Long = System::currentTimeMillis,
    history: StoredHistory? = null,
    io: CoroutineDispatcher = Dispatchers.IO,
) : MviViewModel<RangeState, RangeIntent, Nothing>() {

    /** As `RangeActivity.onCreate`: the stored loss puts the seek bar (clamped to its range), the bar sets the loss. */
    private val progress = MutableStateFlow(initialProgress(lossStore.load()))

    private val plotHistory = observeRange().scanFrom(io, { RangeHistory.stored(history, clock()) }) { lines, values -> lines.next(values, clock()) }

    override val state: StateFlow<RangeState> = combine(plotHistory, progress) { lines, position ->
        stateOf(lines.values, position).copy(history = lines)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), stateOf(null, progress.value))

    override fun onIntent(intent: RangeIntent) {
        when (intent) {
            is RangeIntent.SetLoss -> {
                progress.value = intent.progress
                // the activity stored (loss * 100).toInt() of the double loss, with its rounding down
                lossStore.save((lossOf(intent.progress) * PERCENT).toInt())
            }
        }
    }

    companion object {
        /** The modern time plot shows the last 30 minutes. */
        const val HISTORY_MS = 30 * 60_000L

        const val LOSS_PROGRESS_MAX = 100
        private const val LOSS_OFFSET = 50
        private const val PERCENT = 100.0

        /** The seek bar position of a stored loss (%). */
        fun initialProgress(storedPercent: Int): Int = ((storedPercent / PERCENT * PERCENT).toInt() + LOSS_OFFSET).coerceIn(0, LOSS_PROGRESS_MAX)

        /** The loss (fraction) of a seek bar position. */
        fun lossOf(progress: Int): Double = (progress - LOSS_OFFSET) / PERCENT

        /** "worst - average with loss - best" as `RangeActivity.updateRange`; before any value energy 0, consumptions 1. */
        fun canzeRangeText(values: RangeValues?, loss: Double): String {
            val energy = values?.availableEnergy ?: 0.0
            val range = energy / (values?.averageConsumption ?: 1.0) * PERCENT
            val rangeWorst = energy / (values?.worstAverageConsumption ?: 1.0) * PERCENT
            val rangeBest = energy / (values?.bestAverageConsumption ?: 1.0) * PERCENT
            return String.format(Locale.getDefault(), "%.1f - %.1f - %.1f", rangeWorst, range * (1 - loss), rangeBest)
        }

        private fun stateOf(values: RangeValues?, progress: Int) = RangeState(
            carRange = values?.let { String.format(Locale.getDefault(), "%.1f", it.rangeEstimate) } ?: NO_VALUE,
            canzeRange = canzeRangeText(values, lossOf(progress)),
            lossProgress = progress,
            lossText = String.format(Locale.getDefault(), "%d%%", progress - LOSS_OFFSET),
            values = values,
        )
    }
}
