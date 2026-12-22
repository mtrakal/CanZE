package lu.fisch.canze.ui.busrecord

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import lu.fisch.canze.domain.busrecord.BusRange
import lu.fisch.canze.domain.busrecord.BusRecordResult
import lu.fisch.canze.domain.busrecord.FakeBusPort
import lu.fisch.canze.domain.busrecord.MemoryDump
import lu.fisch.canze.domain.busrecord.RecordBusUseCase
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider

/** Blocks, start and stop, the counts per id and the marks. */
@OptIn(ExperimentalCoroutinesApi::class)
class BusRecorderViewModelTest :
    ShouldSpec({
        should("listen to the chosen blocks and count the frames and changes of each id") {
            val dispatcher = StandardTestDispatcher()
            val port = FakeBusPort(listOf("5D7FF", "5D7FF", "5D700", "42E01"))
            val viewModel = BusRecorderViewModel(RecordBusUseCase(port, MemoryDump()), TestDispatcherProvider(dispatcher))

            viewModel.onIntent(BusRecorderIntent.ToggleRange(0x000))
            viewModel.onIntent(BusRecorderIntent.Dwell(10))
            viewModel.onIntent(BusRecorderIntent.Start)
            TestScope(dispatcher).advanceUntilIdle()

            val state = viewModel.state.value
            port.ranges shouldBe BusRange.ALL.drop(1)
            state.recording shouldBe false
            state.result.shouldBeInstanceOf<BusRecordResult.Done>()
            state.frames shouldBe 4
            state.ids shouldBe listOf(
                BusIdStat(0x42e, 1, "01", 0, changedSinceMark = false),
                BusIdStat(0x5d7, 3, "00", 1, changedSinceMark = false),
            )
        }

        should("not start without a block") {
            val dispatcher = StandardTestDispatcher()
            val viewModel = BusRecorderViewModel(RecordBusUseCase(FakeBusPort(emptyList()), MemoryDump()), TestDispatcherProvider(dispatcher))
            BusRange.ALL.forEach { viewModel.onIntent(BusRecorderIntent.ToggleRange(it.first)) }

            viewModel.onIntent(BusRecorderIntent.Start)

            viewModel.state.value.recording shouldBe false
            viewModel.state.value.canStart shouldBe false
        }
    })
