package lu.fisch.canze.ui.dtc

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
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
import lu.fisch.canze.domain.dtc.DiagnosticEcu
import lu.fisch.canze.domain.dtc.Dtc
import lu.fisch.canze.domain.dtc.DtcClearResult
import lu.fisch.canze.domain.dtc.DtcFailure
import lu.fisch.canze.domain.dtc.DtcProblem
import lu.fisch.canze.domain.dtc.DtcProgress
import lu.fisch.canze.domain.dtc.DtcReadResult
import lu.fisch.canze.domain.dtc.DtcRepository
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the DTC screen draws. */
@Immutable
data class DtcState(
    /** The ECU list of the spinner (mnemonics). */
    val ecus: List<String> = emptyList(),
    val selected: Int = 0,
    /** The text under the buttons, appended to as the query runs. */
    val log: String = "",
)

sealed interface DtcIntent {
    data class SelectEcu(val index: Int) : DtcIntent

    /** "Query": list the active DTCs of the selected ECU. */
    data object Query : DtcIntent

    /** "Clear": clear the DTCs of the selected ECU. */
    data object Clear : DtcIntent
}

/**
 * The DTC screen (was `DtcActivity`). The poller is stopped while the screen is open and started
 * again when it goes ([onCleared]); a query runs until it ends, a new query or the screen going
 * stop it first (the old `StoppableThread`). The log is the activity's text, line by line.
 *
 * [text] resolves the string resources (`AppStrings.getStringSingle`); [cleanupScope] outlives
 * the ViewModel to wait for a running query and restart the poller.
 */
class DtcViewModel(
    private val repository: DtcRepository,
    private val text: (Int) -> String,
    private val cleanupScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : MviViewModel<DtcState, DtcIntent, Nothing>() {

    private val ecus: List<DiagnosticEcu> = repository.ecus()
    private val mutableState = MutableStateFlow(DtcState(ecus = ecus.map { it.mnemonic }, log = text(R.string.help_DTC)))
    override val state: StateFlow<DtcState> = mutableState.asStateFlow()

    /** Stopping the poller when the screen opens. */
    private val start: Job = viewModelScope.launch {
        append(text(R.string.message_PollerStopping))
        if (!repository.startDiagnostics()) {
            append(text(R.string.message_NoConnection))
        } else {
            append(text(R.string.message_Ready))
        }
    }

    /** The running query or clear. */
    private var job: Job? = null

    override fun onIntent(intent: DtcIntent) {
        when (intent) {
            is DtcIntent.SelectEcu -> mutableState.update { it.copy(selected = intent.index) }
            DtcIntent.Query -> launchForSelected { ecu -> query(ecu) }
            DtcIntent.Clear -> launchForSelected { ecu -> clear(ecu) }
        }
    }

    /** Stops the previous query and runs [block] for the selected ECU. */
    private fun launchForSelected(block: suspend (DiagnosticEcu) -> Unit) {
        val previous = job
        val ecu = ecus.getOrNull(state.value.selected)
        job = viewModelScope.launch {
            previous?.cancelAndJoin()
            clearLog()
            if (ecu == null) {
                append(NO_ECU)
                return@launch
            }
            block(ecu)
        }
    }

    private suspend fun query(ecu: DiagnosticEcu) {
        append("Query " + ecu.name + " (renault ID:" + ecu.renaultId + ")\n")
        var onePrinted = false
        val result = repository.read(ecu.mnemonic) { step ->
            if (step is DtcProgress.Found || (step as? DtcProgress.Problem)?.problem is DtcProblem.Uninterpretable) onePrinted = true
            append(progressText(step, text))
        }
        when (result) {
            is DtcReadResult.Failed -> append(failureText(result.reason, text))
            is DtcReadResult.Read -> if (!onePrinted) append(text(R.string.message_NoActiveDtcs))
        }
    }

    private suspend fun clear(ecu: DiagnosticEcu) {
        append(text(R.string.message_clear) + ecu.name + " (renault ID:" + ecu.renaultId + ")\n")
        when (val result = repository.clear(ecu.mnemonic) { append(progressText(it, text)) }) {
            is DtcClearResult.Failed -> append(failureText(result.reason, text))
            is DtcClearResult.Cleared -> append(text(R.string.message_ClearSuccessful))
        }
    }

    private fun clearLog() = mutableState.update { it.copy(log = "") }

    private fun append(more: String) = mutableState.update { it.copy(log = it.log + more) }

    override fun onCleared() {
        val running = listOfNotNull(start, job)
        cleanupScope.launch {
            running.forEach { it.cancelAndJoin() }
            repository.endDiagnostics()
        }
    }

    companion object {
        const val NO_ECU = "No ECU selected\n"

        /** The line `DtcActivity` appended for each step. */
        fun progressText(step: DtcProgress, text: (Int) -> String): String = when (step) {
            DtcProgress.Initialising -> text(R.string.message_SendingInit)
            DtcProgress.SessionStarting -> text(R.string.message_StartTestSession) + " (testerInit)\n"
            is DtcProgress.Requesting -> text(R.string.message_GetDtcs) + step.request + "]\n"
            is DtcProgress.Found -> dtcText(step.dtc)
            is DtcProgress.Problem -> problemText(step.problem, text)
        }

        fun dtcText(dtc: Dtc): String =
            "\n*** DTC" + dtc.code + " (" + dtc.displayCode + ") ***\n" + dtc.description + "\nFlags:" + dtc.flagDescription

        fun problemText(problem: DtcProblem, text: (Int) -> String): String = when (problem) {
            DtcProblem.NoEcuDefinitions -> text(R.string.message_NoEcuDefinition)
            DtcProblem.NoSessionField -> text(R.string.message_NoTestSessionField)
            is DtcProblem.SessionNotStarted -> "Start Diag Session, " + problem.detail + "\n"
            is DtcProblem.NoRequestField -> text(R.string.message_NoGetDtcsField)
            is DtcProblem.UnexpectedAnswer -> text(R.string.message_UnexpectedResult) + problem.answer + "]\n"
            is DtcProblem.Uninterpretable -> "\n*** DTC uninterpretable;" + problem.raw + ") ***\n" + problem.reason
        }

        /** Why a query or clear stopped; a failed clear request shows its error without a line break, as before. */
        fun failureText(failure: DtcFailure, text: (Int) -> String): String = when (failure) {
            DtcFailure.UnknownEcu -> NO_ECU
            DtcFailure.NoConnection -> text(R.string.message_NoConnection)
            DtcFailure.InitFailed -> text(R.string.message_InitFailed)
            DtcFailure.NoClearField -> text(R.string.message_NoClearDtcField)
            is DtcFailure.RequestFailed -> failure.error
            is DtcFailure.UnexpectedAnswer -> text(R.string.message_UnexpectedResult) + failure.answer + "]\n"
        }
    }
}
