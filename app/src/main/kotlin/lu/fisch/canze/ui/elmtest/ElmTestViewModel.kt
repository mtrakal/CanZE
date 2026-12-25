package lu.fisch.canze.ui.elmtest

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.R
import lu.fisch.canze.domain.coroutines.DispatcherProvider
import lu.fisch.canze.domain.elmtest.DongleTestStep
import lu.fisch.canze.domain.elmtest.TestDongleUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the dongle test screen draws: its text. */
@Immutable
data class ElmTestState(val log: String = "")

/** The screen has no actions. */
sealed interface ElmTestIntent

/**
 * The dongle self test (was `ElmTestActivity`): runs once when the screen opens, with the poller
 * stopped; the poller starts again when the screen goes (after a running test has stopped).
 */
class ElmTestViewModel(
    private val testDongle: TestDongleUseCase,
    text: (Int) -> String,
    dispatchers: DispatcherProvider,
    private val cleanupScope: CoroutineScope,
) : MviViewModel<ElmTestState, ElmTestIntent, Nothing>() {

    private val mutableState = MutableStateFlow(ElmTestState())
    override val state: StateFlow<ElmTestState> = mutableState.asStateFlow()

    private val test: Job = viewModelScope.launch(dispatchers.io) {
        testDongle { step ->
            if (step == DongleTestStep.Started) {
                mutableState.update { it.copy(log = "") }
            } else {
                mutableState.update { it.copy(log = it.log + stepText(step, text)) }
            }
        }
    }

    override fun onIntent(intent: ElmTestIntent) = Unit

    override fun onCleared() {
        cleanupScope.launch {
            test.cancelAndJoin()
            testDongle.startPoller()
        }
    }

    companion object {
        /** The text `ElmTestActivity` appended for each step. */
        fun stepText(step: DongleTestStep, text: (Int) -> String): String = MESSAGES[step]?.let(text) ?: composedText(step, text)

        private fun composedText(step: DongleTestStep, text: (Int) -> String): String = when (step) {
            DongleTestStep.DeviceMissing -> "\nDevice is null, initializing...\n"
            DongleTestStep.NoDevice -> text(R.string.message_NoConnection) + "\nDevice could not be initialized. Please check settings.\n"
            DongleTestStep.Connecting -> text(R.string.message_Connecting) + "\n"
            is DongleTestStep.InitFailed -> text(R.string.message_InitFailed) + text(R.string.message_Problem) + step.problem + "\n"
            is DongleTestStep.RequestFailed -> step.error + "\n"
            is DongleTestStep.UnexpectedResult -> text(R.string.message_UnexpectedResult) + step.answer.replace('\r', '•') + "]\n"
            DongleTestStep.DiagnosticsStarted -> "\n\nDongle diagnostics (raw answers):\n"
            is DongleTestStep.DiagnosticsLine -> step.line
            DongleTestStep.DiagnosticsDone -> "\nDiagnostics done.\n"
            DongleTestStep.SpeedStarted -> "\n".repeat(2) + "Dongle speed (small requests, then the whole bus, about 12 s):\n"
            is DongleTestStep.SpeedLine -> step.line
            DongleTestStep.SpeedDone -> "\nSpeed test done.\n"
            else -> ""
        }

        /** The steps that are just one string resource. */
        private val MESSAGES = mapOf(
            DongleTestStep.PollerStopping to R.string.message_PollerStopping,
            DongleTestStep.NoConnection to R.string.message_NoConnection,
            DongleTestStep.Initialising to R.string.message_SendingInit,
            DongleTestStep.Expected to R.string.message_ExpectedResult,
            DongleTestStep.IsoTpRequest to R.string.message_PrepIsoTp,
            DongleTestStep.FieldMissing to R.string.message_FieldNotExists,
            DongleTestStep.EmptyResult to R.string.message_ResultEmpty,
            DongleTestStep.NoFreeFrameTest to R.string.message_NoFreeTesting,
            DongleTestStep.FreeFrameRequest to R.string.message_PrepFree,
            DongleTestStep.NoMessage to R.string.message_MessageNull,
            DongleTestStep.Passed to R.string.message_DevicePassed,
        )
    }
}
