package lu.fisch.canze.ui.busrecord

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.busrecord.BusFrame
import lu.fisch.canze.domain.busrecord.BusRange
import lu.fisch.canze.domain.busrecord.BusRecordResult
import lu.fisch.canze.domain.busrecord.RecordBusUseCase
import lu.fisch.canze.domain.coroutines.DispatcherProvider
import lu.fisch.canze.ui.mvi.MviViewModel

/** What the recorder heard of one id: frames, the last data, how often it changed and whether since the last mark. */
@Immutable
data class BusIdStat(val id: Int, val frames: Int, val last: String, val changes: Int, val changedSinceMark: Boolean)

@Immutable
data class BusRecorderState(
    /** The [BusRange.first] of the blocks to listen to. */
    val ranges: Set<Int> = BusRange.ALL.map { it.first }.toSet(),
    val dwellSeconds: Int = DWELLS.first(),
    val recording: Boolean = false,
    val frames: Int = 0,
    val marks: Int = 0,
    val ids: List<BusIdStat> = emptyList(),
    /** How the last recording ended; null before the first. */
    val result: BusRecordResult? = null,
) {
    val canStart: Boolean get() = !recording && ranges.isNotEmpty()

    companion object {
        /** Seconds per block: short ones find often sent frames, long ones the rare ones. */
        val DWELLS = listOf(3, 10, 30)
    }
}

sealed interface BusRecorderIntent {
    data class ToggleRange(val first: Int) : BusRecorderIntent

    data class Dwell(val seconds: Int) : BusRecorderIntent

    data object Start : BusRecorderIntent

    data object Stop : BusRecorderIntent

    /** "I switched it now": a mark in the recording. */
    data object Mark : BusRecorderIntent
}

/**
 * The bus recorder: [record] runs on io until stopped (or the screen goes); the counts per id are
 * gathered there and shown every [PUBLISH_MS].
 */
class BusRecorderViewModel(private val record: RecordBusUseCase, private val dispatchers: DispatcherProvider) :
    MviViewModel<BusRecorderState, BusRecorderIntent, Nothing>() {

    private val mutableState = MutableStateFlow(BusRecorderState())
    override val state: StateFlow<BusRecorderState> = mutableState.asStateFlow()

    @Volatile
    private var running = false

    @Volatile
    private var lastMarkMs = 0L
    private val stats = ConcurrentHashMap<Int, Stat>()
    private var publisher: Job? = null

    override fun onIntent(intent: BusRecorderIntent) {
        when (intent) {
            is BusRecorderIntent.ToggleRange -> mutableState.update {
                if (it.recording) it else it.copy(ranges = if (intent.first in it.ranges) it.ranges - intent.first else it.ranges + intent.first)
            }

            is BusRecorderIntent.Dwell -> mutableState.update { if (it.recording) it else it.copy(dwellSeconds = intent.seconds) }

            BusRecorderIntent.Start -> start()

            BusRecorderIntent.Stop -> running = false

            BusRecorderIntent.Mark -> mark()
        }
    }

    private fun start() {
        val current = mutableState.value
        if (!current.canStart) return
        stats.clear()
        lastMarkMs = 0L
        running = true
        mutableState.update { it.copy(recording = true, frames = 0, marks = 0, ids = emptyList(), result = null) }
        val ranges = BusRange.ALL.filter { it.first in current.ranges }
        publisher = viewModelScope.launch(dispatchers.default) {
            while (isActive) {
                delay(PUBLISH_MS)
                publish()
            }
        }
        viewModelScope.launch(dispatchers.io) {
            val result = record.record(ranges, current.dwellSeconds * MS, { running }, ::count)
            running = false
            publisher?.cancel()
            publish()
            mutableState.update { it.copy(recording = false, result = result) }
        }
    }

    private fun mark() {
        if (!mutableState.value.recording) return
        val number = mutableState.value.marks + 1
        lastMarkMs = System.currentTimeMillis()
        record.mark(number)
        mutableState.update { it.copy(marks = number) }
    }

    private fun count(frame: BusFrame) {
        stats.compute(frame.id) { _, old ->
            when {
                old == null -> Stat(1, frame.data, 0, 0L)
                old.last == frame.data -> old.copy(frames = old.frames + 1)
                else -> Stat(old.frames + 1, frame.data, old.changes + 1, frame.timeMs)
            }
        }
    }

    private fun publish() {
        val mark = lastMarkMs
        val ids = stats.entries.sortedBy { it.key }.map { (id, s) -> BusIdStat(id, s.frames, s.last, s.changes, mark > 0 && s.changedAtMs >= mark) }
        mutableState.update { it.copy(frames = ids.sumOf { s -> s.frames }, ids = ids) }
    }

    override fun onCleared() {
        // the recording ends; the use case starts the poller again
        running = false
    }

    private data class Stat(val frames: Int, val last: String, val changes: Int, val changedAtMs: Long)

    private companion object {
        const val PUBLISH_MS = 500L
        const val MS = 1000L
    }
}
