package lu.fisch.canze.ui.alldata

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.R
import lu.fisch.canze.domain.alldata.AllDataStep
import lu.fisch.canze.domain.alldata.QueryAllDataUseCase
import lu.fisch.canze.domain.dump.DumpWriter
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the "All data" screen draws. */
@Immutable
data class AllDataState(
    /** The ECU list of the spinner (mnemonics). */
    val ecus: List<String> = emptyList(),
    val selected: Int = 0,
    /** The text under the button: the fields of every frame, as the query runs. */
    val log: String = "",
    /** The progress spinner in the middle of the screen. */
    val busy: Boolean = false,
)

sealed interface AllDataIntent {
    data class SelectEcu(val index: Int) : AllDataIntent

    /** "All data": read every frame of the selected ECU. */
    data object Query : AllDataIntent
}

/**
 * "All data" (was `AllDataActivity`). The poller is stopped while the screen is open and started
 * again when it goes; a query runs until it ends, a new query or the screen going stop it first.
 *
 * The text and the dump file are written as before: plain lines go straight to the screen, the
 * field lines in blocks of [BUFFERED_LINES] (each block also once more to the dump, an old quirk),
 * the dump stays "open" after a query (later lines fail to write, ignored), the spinner stays on
 * when the ECU has no definitions.
 */
class AllDataViewModel(
    private val queryAllData: QueryAllDataUseCase,
    private val dump: DumpWriter,
    private val messages: UserMessages,
    private val text: (Int) -> String,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val cleanupScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : MviViewModel<AllDataState, AllDataIntent, Nothing>() {

    private val mutableState = MutableStateFlow(AllDataState(ecus = queryAllData.ecus().map { it.mnemonic }))
    override val state: StateFlow<AllDataState> = mutableState.asStateFlow()

    private var dumpInProgress = false
    private var buffer: StringBuilder? = null
    private var bufferedLines = 0

    /** Stopping the poller when the screen opens. */
    private val start: Job = viewModelScope.launch(io) {
        setBusy(true)
        if (!queryAllData.stopPoller()) append(text(R.string.message_NoConnection))
        setBusy(false)
    }

    /** The running query. */
    private var job: Job? = null

    override fun onIntent(intent: AllDataIntent) {
        when (intent) {
            is AllDataIntent.SelectEcu -> mutableState.update { it.copy(selected = intent.index) }
            AllDataIntent.Query -> query()
        }
    }

    private fun query() {
        val mnemonic = state.value.ecus.getOrNull(state.value.selected) ?: return
        val ecu = queryAllData.findEcu(mnemonic)
        if (ecu == null) {
            append("Can't find ECU:$mnemonic")
            return
        }
        val previous = job
        job = viewModelScope.launch(io) {
            previous?.cancelAndJoin()
            queryAllData(ecu, ::show)
        }
    }

    /** The text, dump and spinner for each step, as `AllDataActivity`. */
    private fun show(step: AllDataStep) {
        when (step) {
            is AllDataStep.Started -> {
                mutableState.update { it.copy(log = "", busy = true) }
                append("Query " + step.ecu.name + " (renault ID:" + step.ecu.renaultId + ")")
            }

            AllDataStep.NoDefinitions -> append(text(R.string.message_NoEcuDefinition))

            AllDataStep.Initialising -> append(text(R.string.message_SendingInit))

            AllDataStep.InitFailed -> {
                append(text(R.string.message_InitFailed))
                setBusy(false)
            }

            is AllDataStep.Ready -> openDump(step.ecu.mnemonic)

            AllDataStep.SessionStarting -> append(text(R.string.message_StartTestSession) + " (testerInit)")

            AllDataStep.NoSessionField -> append(text(R.string.message_NoTestSessionField))

            is AllDataStep.SessionNotStarted -> append("Start Diag Session, " + step.detail)

            is AllDataStep.Fields -> step.lines.forEach(::appendBuffered)

            AllDataStep.ReinitFailed -> appendBuffered(text(R.string.message_InitFailed))

            AllDataStep.Finished -> finish()
        }
    }

    private fun finish() {
        appendBuffered("")
        closeDump(toast = true)
        messages.show(UserMessage.Resource(R.string.message_DumpDone))
        setBusy(false)
    }

    private fun openDump(name: String) {
        dumpInProgress = false
        val path = dump.open(name) ?: return
        dumpInProgress = true
        messages.show(UserMessage.Text(String.format(Locale.getDefault(), text(R.string.format_DumpWriting), path)))
    }

    private fun closeDump(toast: Boolean) {
        if (!dumpInProgress) return
        // the next query writes its first line before it opens its dump
        dumpInProgress = false
        dump.close()
        if (toast) messages.show(UserMessage.Text("Done."))
    }

    private fun append(more: String) {
        if (dumpInProgress) dump.write(more)
        mutableState.update { it.copy(log = it.log + more) }
    }

    /** A line for the screen in blocks (fewer redraws), as `appendResultBuffered`; "" flushes. */
    private fun appendBuffered(line: String) {
        if (dumpInProgress) dump.write(line)
        if (bufferedLines-- == 0 || line.isEmpty()) {
            buffer?.let { append(it.toString()) }
            buffer = StringBuilder()
            bufferedLines = BUFFERED_LINES
        }
        buffer?.append(line)?.append("\n")
    }

    private fun setBusy(busy: Boolean) = mutableState.update { it.copy(busy = busy) }

    override fun onCleared() {
        val running = listOfNotNull(start, job)
        cleanupScope.launch {
            running.forEach { it.cancelAndJoin() }
            closeDump(toast = false)
            queryAllData.restart()
        }
    }

    companion object {
        /** Field lines collected before they are shown. */
        const val BUFFERED_LINES = 100
    }
}
