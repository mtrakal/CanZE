package lu.fisch.canze.ui.research

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.messages.RecordingUserMessages
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FakePollerControl
import lu.fisch.canze.domain.research.FakeResearchDefinitions
import lu.fisch.canze.domain.research.ResearchField
import lu.fisch.canze.domain.research.ResearchLoad
import lu.fisch.canze.domain.research.ResearchUseCase

@OptIn(ExperimentalCoroutinesApi::class)
class ResearchViewModelTest :
    ShouldSpec({
        val dispatcher = UnconfinedTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        val odometer = ResearchField("7ec.623206.24", "Odometer (km)", 0, false)

        class Fixture(result: ResearchLoad = ResearchLoad.Loaded(listOf(odometer))) {
            val obd = FakeObdRepository()
            val poller = FakePollerControl()
            val definitions = FakeResearchDefinitions(result)
            val store = ViewModelStore()
            private val useCase = ResearchUseCase(obd, definitions, poller, RecordingUserMessages())
            private val factory = viewModelFactory { initializer { ResearchViewModel(useCase, TestScope(dispatcher), TestDispatcherProvider(dispatcher)) } }
            val viewModel by lazy { ViewModelProvider.create(store, factory)[ResearchViewModel::class] }
        }

        should("show the research fields with a dash until their first value") {
            runTest(dispatcher) {
                val f = Fixture()
                f.obd.emit(mapOf(odometer.sid to Double.NaN))

                val rows = f.viewModel.state.first { it.rows.first().label.isNotEmpty() }.rows

                rows.size shouldBe ResearchUseCase.SHOWN_FIELDS
                rows.first() shouldBe ResearchRow("Odometer (km)", "-")
                rows[1] shouldBe ResearchRow()
            }
        }

        should("close the screen without a research file") {
            runTest(dispatcher) {
                val f = Fixture(ResearchLoad.Failed("Research.onCreate: SDcard not writeable"))
                val effects = mutableListOf<ResearchEffect>()
                val collecting = launch { f.viewModel.effects.collect { effects += it } }

                effects shouldBe listOf<ResearchEffect>(ResearchEffect.Close)
                collecting.cancel()
            }
        }

        should("restore the car's fields when the screen goes") {
            val f = Fixture()
            f.viewModel

            f.store.clear()

            f.definitions.calls shouldBe listOf("load", "restore fieldLog=true")
            f.poller.calls shouldBe listOf("stop", "restart", "stop", "restart")
        }

        should("fill the 20 rows from the first fields") {
            val fields = (0 until 25).map { ResearchField("7ec.$it", "F$it ()", 0, false) }

            val state = ResearchViewModel.stateOf(fields, mapOf("7ec.3" to "42"))

            state.rows.size shouldBe ResearchUseCase.SHOWN_FIELDS
            state.rows[3] shouldBe ResearchRow("F3 ()", "42")
            state.rows.last() shouldBe ResearchRow("F19 ()", "-")
        }
    })
