package lu.fisch.canze.ui.firmware

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.firmware.FirmwareEcu
import lu.fisch.canze.domain.firmware.FirmwareKind
import lu.fisch.canze.domain.firmware.FirmwareUseCase
import lu.fisch.canze.domain.firmware.VersionSlot
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the firmware screen (and the Twingo / Twizy test screens) draws. */
@Immutable
data class FirmwareState(
    val kind: FirmwareKind,
    /** The ECU lines, "EVC (Electric Vehicle Controller EVC)"; empty on the test screens. */
    val ecus: List<String> = emptyList(),
    /** Index of the tapped ECU (grey bar). */
    val selected: Int? = null,
    /** The four version lines under the list (diag version, supplier, soft, version). */
    val versions: List<String> = List(VersionSlot.entries.size) { "" },
    /** Writing the CSV: the spinner shows and the button is disabled. */
    val dumping: Boolean = false,
)

sealed interface FirmwareIntent {
    data class SelectEcu(val index: Int) : FirmwareIntent

    /** "Write all to csv". */
    data object WriteAll : FirmwareIntent

    data class OpenLink(val url: String) : FirmwareIntent
}

sealed interface FirmwareEffect {
    data class OpenUri(val url: String) : FirmwareEffect

    /** More ECUs than the layout had lines for (29): the old "No view with id 'lEcu<index>'" toast. */
    data class NoView(val index: Int) : FirmwareEffect
}

/**
 * The logic of `FirmwareActivity` / `TwingoTestActivity` / `TwizyTestActivity`: the poller stops
 * when the screen opens; one query runs at a time (a new one cancels the previous, as the
 * activities stopped their query thread) on [io]; when the screen goes the query is cancelled and
 * [FirmwareUseCase.finish] restarts the poller in [cleanupScope] (it outlives the ViewModel).
 */
class FirmwareViewModel(
    private val firmware: FirmwareUseCase,
    private val kind: FirmwareKind,
    private val cleanupScope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : MviViewModel<FirmwareState, FirmwareIntent, FirmwareEffect>() {

    private val listed: List<FirmwareEcu> = if (kind.listsEcus) firmware.listedEcus() else emptyList()
    private val shown: List<FirmwareEcu> = listed.take(ECU_LINES)

    private val mutableState = MutableStateFlow(FirmwareState(kind, ecus = shown.map { it.mnemonic + " (" + it.name + ")" }))
    override val state: StateFlow<FirmwareState> = mutableState.asStateFlow()

    private var query: Job? = null
    private val started: Job

    init {
        // the layout had 29 lines; every further ECU got a toast with the next free line
        repeat(listed.size - shown.size) { sendEffect(FirmwareEffect.NoView(shown.size)) }
        started = viewModelScope.launch(io) { firmware.start() }
    }

    override fun onIntent(intent: FirmwareIntent) {
        when (intent) {
            is FirmwareIntent.SelectEcu -> select(intent.index)
            FirmwareIntent.WriteAll -> writeAll()
            is FirmwareIntent.OpenLink -> sendEffect(FirmwareEffect.OpenUri(intent.url))
        }
    }

    private fun select(index: Int) {
        if (firmware.dumpInProgress) return
        val ecu = shown.getOrNull(index) ?: return
        // the selection bar, old values cleared
        mutableState.update { it.copy(selected = index, versions = EMPTY_VERSIONS) }
        restartQuery {
            mutableState.update { it.copy(versions = EMPTY_VERSIONS) }
            firmware.readOne(ecu) { slot, text -> showVersion(slot, text) }
        }
    }

    private fun writeAll() {
        restartQuery {
            val finished = firmware.dumpAll(kind) { mutableState.update { it.copy(dumping = true) } }
            if (finished) mutableState.update { it.copy(dumping = false) }
        }
    }

    /** Stops the running query (and waits for it), then starts [block]. */
    private fun restartQuery(block: suspend () -> Unit) {
        val previous = query
        query = viewModelScope.launch(io) {
            previous?.cancelAndJoin()
            started.join()
            block()
        }
    }

    private fun showVersion(slot: VersionSlot, text: String) {
        mutableState.update { state -> state.copy(versions = state.versions.toMutableList().also { it[slot.ordinal] = text }) }
    }

    override fun onCleared() {
        val running = query
        cleanupScope.launch {
            running?.join()
            firmware.finish(kind)
        }
    }

    companion object {
        /** `lEcu0` … `lEcu28` in `activity_firmware.xml`. */
        const val ECU_LINES = 29

        private val EMPTY_VERSIONS = List(VersionSlot.entries.size) { "" }
    }
}
