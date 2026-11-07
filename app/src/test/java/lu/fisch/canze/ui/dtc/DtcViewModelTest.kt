package lu.fisch.canze.ui.dtc

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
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

private const val EVC_HEADER = "Electric Vehicle Controller (renault ID:946)\n"

/** The texts of `DtcActivity` from the repository's steps; the repository is a mock playing [steps] back. */
@OptIn(ExperimentalCoroutinesApi::class)
class DtcViewModelTest :
    ShouldSpec({
        val dispatcher = UnconfinedTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        /** "<name of the string>" instead of the text. */
        val text: (Int) -> String = { id -> "<" + STRING_NAMES.getValue(id) + ">" }

        var steps = listOf<DtcProgress>()

        fun repository(
            connected: Boolean = true,
            read: DtcReadResult = DtcReadResult.Read(emptyList(), emptyList()),
            clear: DtcClearResult = DtcClearResult.Cleared(emptyList()),
        ): DtcRepository = mockk(relaxed = true) {
            every { ecus() } returns listOf(DiagnosticEcu("EVC", "Electric Vehicle Controller", 946), DiagnosticEcu("BCB", "Charger", 1))
            coEvery { startDiagnostics() } returns connected
            coEvery { read(any(), any()) } coAnswers {
                steps.forEach(secondArg<(DtcProgress) -> Unit>())
                read
            }
            coEvery { clear(any(), any()) } coAnswers {
                steps.forEach(secondArg<(DtcProgress) -> Unit>())
                clear
            }
        }

        fun viewModel(repository: DtcRepository, store: ViewModelStore = ViewModelStore()): DtcViewModel = ViewModelProvider.create(
            store,
            viewModelFactory { initializer { DtcViewModel(repository, text, CoroutineScope(dispatcher)) } },
        )[DtcViewModel::class.java]

        beforeTest { steps = emptyList() }

        should("stop the poller after the help text") {
            viewModel(repository()).state.value.log shouldBe "<help_DTC><message_PollerStopping><message_Ready>"
            viewModel(repository(connected = false)).state.value.log shouldBe "<help_DTC><message_PollerStopping><message_NoConnection>"
        }

        should("list the ECUs and query the selected one") {
            val repository = repository()
            val viewModel = viewModel(repository)
            viewModel.state.value.ecus shouldBe listOf("EVC", "BCB")

            viewModel.onIntent(DtcIntent.SelectEcu(1))
            viewModel.onIntent(DtcIntent.Query)

            viewModel.state.value.selected shouldBe 1
            coVerify { repository.read("BCB", any()) }
        }

        should("print the steps of a query as DtcActivity") {
            steps = listOf(
                DtcProgress.Problem(DtcProblem.NoEcuDefinitions),
                DtcProgress.Initialising,
                DtcProgress.SessionStarting,
                DtcProgress.Requesting("5902ff"),
                DtcProgress.Found(Dtc("c11787", "U1117", "Lost communication", 0x09, "Test failed")),
                DtcProgress.Problem(DtcProblem.UnexpectedAnswer("5902aa", "7f1931")),
                DtcProgress.Requesting("5902bb"),
                DtcProgress.Problem(DtcProblem.NoRequestField("5902bb")),
            )
            val viewModel = viewModel(repository())

            viewModel.onIntent(DtcIntent.Query)

            viewModel.state.value.log shouldBe "Query " + EVC_HEADER +
                "<message_NoEcuDefinition><message_SendingInit><message_StartTestSession> (testerInit)\n" +
                "<message_GetDtcs>5902ff]\n" +
                "\n*** DTCc11787 (U1117) ***\nLost communication\nFlags:Test failed" +
                "<message_UnexpectedResult>7f1931]\n" +
                "<message_GetDtcs>5902bb]\n<message_NoGetDtcsField>"
        }

        should("say when there are no active DTCs") {
            steps = listOf(DtcProgress.Initialising, DtcProgress.Requesting("5902ff"))
            val viewModel = viewModel(repository())

            viewModel.onIntent(DtcIntent.Query)

            viewModel.state.value.log shouldBe "Query " + EVC_HEADER + "<message_SendingInit><message_GetDtcs>5902ff]\n<message_NoActiveDtcs>"
        }

        should("count an uninterpretable block as printed") {
            steps = listOf(DtcProgress.Problem(DtcProblem.Uninterpretable("c11787zz", "bad")))
            val viewModel = viewModel(repository())

            viewModel.onIntent(DtcIntent.Query)

            viewModel.state.value.log shouldBe "Query " + EVC_HEADER + "\n*** DTC uninterpretable;c11787zz) ***\nbad"
        }

        should("print why a query failed") {
            steps = listOf(DtcProgress.Initialising)
            val noConnection = viewModel(repository(read = DtcReadResult.Failed(DtcFailure.NoConnection, emptyList())))
            noConnection.onIntent(DtcIntent.Query)
            noConnection.state.value.log shouldBe "Query " + EVC_HEADER + "<message_SendingInit><message_NoConnection>"

            steps = listOf(
                DtcProgress.Initialising,
                DtcProgress.SessionStarting,
                DtcProgress.Problem(DtcProblem.SessionNotStarted("unexpected result [7f]")),
            )
            val noSession = viewModel(repository(read = DtcReadResult.Failed(DtcFailure.InitFailed, emptyList())))
            noSession.onIntent(DtcIntent.Query)
            noSession.state.value.log shouldBe "Query " + EVC_HEADER +
                "<message_SendingInit><message_StartTestSession> (testerInit)\nStart Diag Session, unexpected result [7f]\n<message_InitFailed>"
        }

        should("print the steps of a clear as DtcActivity") {
            steps = listOf(DtcProgress.Initialising, DtcProgress.Initialising)
            val cleared = viewModel(repository())
            cleared.onIntent(DtcIntent.Clear)
            cleared.state.value.log shouldBe "<message_clear>" + EVC_HEADER + "<message_SendingInit><message_SendingInit><message_ClearSuccessful>"

            // the error text without a line break, as before
            val timeout = viewModel(repository(clear = DtcClearResult.Failed(DtcFailure.RequestFailed("-E-timeout"), emptyList())))
            timeout.onIntent(DtcIntent.Clear)
            timeout.state.value.log shouldBe "<message_clear>" + EVC_HEADER + "<message_SendingInit><message_SendingInit>-E-timeout"

            steps = listOf(DtcProgress.Initialising)
            val noField = viewModel(repository(clear = DtcClearResult.Failed(DtcFailure.NoClearField, emptyList())))
            noField.onIntent(DtcIntent.Clear)
            noField.state.value.log shouldBe "<message_clear>" + EVC_HEADER + "<message_SendingInit><message_NoClearDtcField>"

            val unexpected = viewModel(repository(clear = DtcClearResult.Failed(DtcFailure.UnexpectedAnswer("7f1422"), emptyList())))
            unexpected.onIntent(DtcIntent.Clear)
            unexpected.state.value.log shouldBe "<message_clear>" + EVC_HEADER + "<message_SendingInit><message_UnexpectedResult>7f1422]\n"
        }

        should("restart the poller when the screen goes") {
            val repository = repository()
            val store = ViewModelStore()
            viewModel(repository, store)

            store.clear()

            coVerifyOrder {
                repository.startDiagnostics()
                repository.endDiagnostics()
            }
        }
    })

private val STRING_NAMES = mapOf(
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
