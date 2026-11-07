package lu.fisch.canze.ui.range

import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.range.ObserveRangeUseCase
import lu.fisch.canze.domain.range.RangeLossStore
import lu.fisch.canze.domain.range.RangeValues
import lu.fisch.canze.ui.mvi.MviViewModel

/** `@string/default_Dash`: the text of a value before the first update. */
private const val NO_VALUE = "-"

/** Everything the range screen draws. */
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
)

sealed interface RangeIntent {
    /** The loss seek bar was moved to [progress]. */
    data class SetLoss(val progress: Int) : RangeIntent
}

/**
 * The range screen (was `RangeActivity`): the car's estimate and CanZE's from the available energy
 * and the average consumptions, with a driving style loss the user sets (stored).
 */
class RangeViewModel(observeRange: ObserveRangeUseCase, private val lossStore: RangeLossStore) : MviViewModel<RangeState, RangeIntent, Nothing>() {

    /** As `RangeActivity.onCreate`: the stored loss puts the seek bar (clamped to its range), the bar sets the loss. */
    private val progress = MutableStateFlow(initialProgress(lossStore.load()))

    override val state: StateFlow<RangeState> = combine(observeRange(), progress) { values, position ->
        stateOf(values, position)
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
