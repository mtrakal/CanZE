package lu.fisch.canze.ui.alldata

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.R
import lu.fisch.canze.domain.alldata.AllDataSource
import lu.fisch.canze.domain.alldata.EcuFrame
import lu.fisch.canze.domain.alldata.QueryAllDataUseCase
import lu.fisch.canze.domain.alldata.QueryEcu
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.dump.DumpWriter
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId

/** The texts, the dump and the toasts of `AllDataActivity`; the source and the dump are mocks. */
@OptIn(ExperimentalCoroutinesApi::class)
class AllDataViewModelTest :
    ShouldSpec({
        val dispatcher = UnconfinedTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        val evc = QueryEcu("EVC", "Electric Vehicle Controller", 946, 0x7ec, "50c0", sessionRequired = false)
        val text: (Int) -> String = { id ->
            when (id) {
                R.string.format_DumpWriting -> "Wait, writing %s"
                R.string.message_NoConnection -> "<NoConnection>"
                R.string.message_SendingInit -> "<SendingInit>"
                R.string.message_InitFailed -> "<InitFailed>"
                R.string.message_NoEcuDefinition -> "<NoEcuDefinition>"
                else -> "<$id>"
            }
        }

        /** A frame with [fields] fields. */
        fun frame(responseId: String, fields: Int): EcuFrame = object : EcuFrame {
            override val id = FrameId(0x7ec, responseId)
            override val isSubframe = true

            override fun fieldLines(error: String) = (1..fields).map { "$responseId.$it" }
        }

        fun source(frames: List<EcuFrame> = emptyList(), connected: Boolean = true, loads: Boolean = true): AllDataSource = mockk(relaxed = true) {
            every { ecus() } returns listOf(evc)
            every { findEcu("EVC") } returns evc
            every { loadEcu(any()) } returns loads
            every { initDevice() } returns true
            every { frames() } returns frames
            coEvery { stopPoller() } returns connected
        }

        fun dump(path: String? = "/CanZE/EVC.txt"): DumpWriter = mockk(relaxed = true) { every { open(any()) } returns path }

        val messages: UserMessages = mockk(relaxed = true)

        fun viewModel(source: AllDataSource, dump: DumpWriter = dump(), store: ViewModelStore = ViewModelStore()) = ViewModelProvider.create(
            store,
            viewModelFactory {
                initializer {
                    AllDataViewModel(
                        QueryAllDataUseCase(source, FakeObdRepository()),
                        dump,
                        messages,
                        text,
                        TestDispatcherProvider(dispatcher),
                        CoroutineScope(dispatcher),
                    )
                }
            },
        )[AllDataViewModel::class.java]

        should("list the ECUs and stop the poller") {
            val connected = viewModel(source())
            connected.state.value shouldBe AllDataState(ecus = listOf("EVC"))

            viewModel(source(connected = false)).state.value.log shouldBe "<NoConnection>"
        }

        should("show the fields in blocks of 100 lines and write them to the dump") {
            val dump = dump()
            val viewModel = viewModel(source(listOf(frame("622002", 150))), dump)

            viewModel.onIntent(AllDataIntent.Query)

            val lines = (1..150).joinToString("") { "622002.$it\n" }
            viewModel.state.value.log shouldBe "Query Electric Vehicle Controller (renault ID:946)<SendingInit>$lines"
            viewModel.state.value.busy shouldBe false
            verify { dump.open("EVC") }
            // every line, then each block shown (101 lines, the rest at the end) once more: as before
            verify(exactly = 1) { dump.write("622002.1") }
            verify(exactly = 1) { dump.write((1..101).joinToString("") { "622002.$it\n" }) }
            verify(exactly = 1) { dump.write((102..150).joinToString("") { "622002.$it\n" }) }
            verifyOrder {
                messages.show(UserMessage.Text("Wait, writing /CanZE/EVC.txt"))
                dump.close()
                messages.show(UserMessage.Text("Done."))
                messages.show(UserMessage.Resource(R.string.message_DumpDone))
            }
        }

        should("keep the spinner on when the ECU has no definitions, as before") {
            val viewModel = viewModel(source(loads = false))

            viewModel.onIntent(AllDataIntent.Query)

            viewModel.state.value.log shouldBe "Query Electric Vehicle Controller (renault ID:946)<NoEcuDefinition>"
            viewModel.state.value.busy shouldBe true
        }

        should("work without a dump file") {
            val dump = dump(path = null)
            val viewModel = viewModel(source(listOf(frame("622002", 1))), dump)

            viewModel.onIntent(AllDataIntent.Query)

            viewModel.state.value.log shouldBe "Query Electric Vehicle Controller (renault ID:946)<SendingInit>622002.1\n"
            verify(exactly = 0) { dump.write(any()) }
            verify(exactly = 0) { dump.close() }
        }

        should("say when the ECU is not known") {
            val source = source().also { every { it.findEcu("EVC") } returns null }
            val viewModel = viewModel(source)

            viewModel.onIntent(AllDataIntent.Query)

            viewModel.state.value.log shouldBe "Can't find ECU:EVC"
        }

        should("close the dump and restart the poller when the screen goes") {
            val source = source(listOf(frame("622002", 1)))
            val dump = dump()
            val store = ViewModelStore()
            viewModel(source, dump, store).onIntent(AllDataIntent.Query)

            store.clear()

            coVerify { source.restart() }
            // closed when the query finished; leaving the screen does not close it again
            verify(exactly = 1) { dump.close() }
        }
    })
