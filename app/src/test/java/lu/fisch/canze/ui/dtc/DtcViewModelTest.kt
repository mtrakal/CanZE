package lu.fisch.canze.ui.dtc

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.R
import lu.fisch.canze.domain.dtc.DiagnosticEcu
import lu.fisch.canze.domain.dtc.Dtc
import lu.fisch.canze.domain.dtc.DtcClearResult
import lu.fisch.canze.domain.dtc.DtcFailure
import lu.fisch.canze.domain.dtc.DtcProblem
import lu.fisch.canze.domain.dtc.DtcProgress
import lu.fisch.canze.domain.dtc.DtcReadResult
import lu.fisch.canze.domain.dtc.DtcRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DtcViewModelTest {

    /** Plays back [steps] and returns [readResult] / [clearResult]. */
    private class FakeDtcRepository : DtcRepository {
        var connected = true
        var steps = listOf<DtcProgress>()
        var readResult: DtcReadResult = DtcReadResult.Read(emptyList(), emptyList())
        var clearResult: DtcClearResult = DtcClearResult.Cleared(emptyList())
        val calls = mutableListOf<String>()

        override fun ecus() = listOf(DiagnosticEcu("EVC", "Electric Vehicle Controller", 946), DiagnosticEcu("BCB", "Charger", 1))

        override suspend fun startDiagnostics(): Boolean {
            calls += "start"
            return connected
        }

        override suspend fun read(ecuMnemonic: String, progress: (DtcProgress) -> Unit): DtcReadResult {
            calls += "read $ecuMnemonic"
            steps.forEach(progress)
            return readResult
        }

        override suspend fun clear(ecuMnemonic: String, progress: (DtcProgress) -> Unit): DtcClearResult {
            calls += "clear $ecuMnemonic"
            steps.forEach(progress)
            return clearResult
        }

        override suspend fun endDiagnostics() {
            calls += "end"
        }
    }

    private val repository = FakeDtcRepository()
    private val dispatcher = UnconfinedTestDispatcher()

    /** "<name of the string>" instead of the text. */
    private val text: (Int) -> String = { id -> "<" + STRING_NAMES.getValue(id) + ">" }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val store = ViewModelStore()

    private fun viewModel(): DtcViewModel = ViewModelProvider.create(
        store,
        viewModelFactory { initializer { DtcViewModel(repository, text, CoroutineScope(dispatcher)) } },
    )[DtcViewModel::class.java]

    @Test
    fun opening_stopsThePollerAfterTheHelpText() {
        assertEquals("<help_DTC><message_PollerStopping><message_Ready>", viewModel().state.value.log)
        assertEquals(listOf("start"), repository.calls)

        repository.connected = false
        store.clear()
        assertEquals("<help_DTC><message_PollerStopping><message_NoConnection>", viewModel().state.value.log)
    }

    @Test
    fun theSpinnerListsTheEcus() {
        val viewModel = viewModel()
        assertEquals(listOf("EVC", "BCB"), viewModel.state.value.ecus)

        viewModel.onIntent(DtcIntent.SelectEcu(1))
        viewModel.onIntent(DtcIntent.Query)

        assertEquals(1, viewModel.state.value.selected)
        assertEquals("read BCB", repository.calls.last())
    }

    @Test
    fun query_printsTheStepsAsDtcActivity() {
        repository.steps = listOf(
            DtcProgress.Problem(DtcProblem.NoEcuDefinitions),
            DtcProgress.Initialising,
            DtcProgress.SessionStarting,
            DtcProgress.Requesting("5902ff"),
            DtcProgress.Found(Dtc("c11787", "U1117", "Lost communication", 0x09, "Test failed")),
            DtcProgress.Problem(DtcProblem.UnexpectedAnswer("5902aa", "7f1931")),
            DtcProgress.Requesting("5902bb"),
            DtcProgress.Problem(DtcProblem.NoRequestField("5902bb")),
        )
        val viewModel = viewModel()

        viewModel.onIntent(DtcIntent.Query)

        assertEquals(
            "Query Electric Vehicle Controller (renault ID:946)\n" +
                "<message_NoEcuDefinition><message_SendingInit><message_StartTestSession> (testerInit)\n" +
                "<message_GetDtcs>5902ff]\n" +
                "\n*** DTCc11787 (U1117) ***\nLost communication\nFlags:Test failed" +
                "<message_UnexpectedResult>7f1931]\n" +
                "<message_GetDtcs>5902bb]\n<message_NoGetDtcsField>",
            viewModel.state.value.log,
        )
    }

    @Test
    fun query_withoutActiveDtcs() {
        repository.steps = listOf(DtcProgress.Initialising, DtcProgress.Requesting("5902ff"))
        val viewModel = viewModel()

        viewModel.onIntent(DtcIntent.Query)

        assertEquals(
            "Query Electric Vehicle Controller (renault ID:946)\n<message_SendingInit><message_GetDtcs>5902ff]\n<message_NoActiveDtcs>",
            viewModel.state.value.log,
        )
    }

    @Test
    fun query_anUninterpretableBlockCountsAsPrinted() {
        repository.steps = listOf(DtcProgress.Problem(DtcProblem.Uninterpretable("c11787zz", "bad")))
        val viewModel = viewModel()

        viewModel.onIntent(DtcIntent.Query)

        assertEquals(
            "Query Electric Vehicle Controller (renault ID:946)\n\n*** DTC uninterpretable;c11787zz) ***\nbad",
            viewModel.state.value.log,
        )
    }

    @Test
    fun query_failures() {
        repository.steps = listOf(DtcProgress.Initialising)
        repository.readResult = DtcReadResult.Failed(DtcFailure.NoConnection, emptyList())
        val viewModel = viewModel()

        viewModel.onIntent(DtcIntent.Query)
        assertEquals("Query Electric Vehicle Controller (renault ID:946)\n<message_SendingInit><message_NoConnection>", viewModel.state.value.log)

        repository.steps = listOf(DtcProgress.Initialising, DtcProgress.SessionStarting, DtcProgress.Problem(DtcProblem.SessionNotStarted("unexpected result [7f]")))
        repository.readResult = DtcReadResult.Failed(DtcFailure.InitFailed, emptyList())
        viewModel.onIntent(DtcIntent.Query)
        assertEquals(
            "Query Electric Vehicle Controller (renault ID:946)\n<message_SendingInit><message_StartTestSession> (testerInit)\n" +
                "Start Diag Session, unexpected result [7f]\n<message_InitFailed>",
            viewModel.state.value.log,
        )
    }

    @Test
    fun clear_printsTheStepsAsDtcActivity() {
        repository.steps = listOf(DtcProgress.Initialising, DtcProgress.Initialising)
        val viewModel = viewModel()

        viewModel.onIntent(DtcIntent.Clear)
        assertEquals(
            "<message_clear>Electric Vehicle Controller (renault ID:946)\n<message_SendingInit><message_SendingInit><message_ClearSuccessful>",
            viewModel.state.value.log,
        )

        repository.clearResult = DtcClearResult.Failed(DtcFailure.RequestFailed("-E-timeout"), emptyList())
        viewModel.onIntent(DtcIntent.Clear)
        assertEquals(
            "<message_clear>Electric Vehicle Controller (renault ID:946)\n<message_SendingInit><message_SendingInit>-E-timeout",
            viewModel.state.value.log,
        )

        repository.steps = listOf(DtcProgress.Initialising)
        repository.clearResult = DtcClearResult.Failed(DtcFailure.NoClearField, emptyList())
        viewModel.onIntent(DtcIntent.Clear)
        assertEquals(
            "<message_clear>Electric Vehicle Controller (renault ID:946)\n<message_SendingInit><message_NoClearDtcField>",
            viewModel.state.value.log,
        )

        repository.clearResult = DtcClearResult.Failed(DtcFailure.UnexpectedAnswer("7f1422"), emptyList())
        viewModel.onIntent(DtcIntent.Clear)
        assertEquals(
            "<message_clear>Electric Vehicle Controller (renault ID:946)\n<message_SendingInit><message_UnexpectedResult>7f1422]\n",
            viewModel.state.value.log,
        )
    }

    @Test
    fun leaving_restartsThePoller() {
        viewModel()

        store.clear()

        assertEquals(listOf("start", "end"), repository.calls)
    }

    private companion object {
        val STRING_NAMES = mapOf(
            R.string.help_DTC to "help_DTC",
            R.string.message_PollerStopping to "message_PollerStopping",
            R.string.message_Ready to "message_Ready",
            R.string.message_NoConnection to "message_NoConnection",
            R.string.message_NoEcuDefinition to "message_NoEcuDefinition",
            R.string.message_SendingInit to "message_SendingInit",
            R.string.message_InitFailed to "message_InitFailed",
            R.string.message_StartTestSession to "message_StartTestSession",
            R.string.message_NoTestSessionField to "message_NoTestSessionField",
            R.string.message_UnexpectedResult to "message_UnexpectedResult",
            R.string.message_GetDtcs to "message_GetDtcs",
            R.string.message_NoGetDtcsField to "message_NoGetDtcsField",
            R.string.message_NoActiveDtcs to "message_NoActiveDtcs",
            R.string.message_clear to "message_clear",
            R.string.message_NoClearDtcField to "message_NoClearDtcField",
            R.string.message_ClearSuccessful to "message_ClearSuccessful",
        )
    }
}
