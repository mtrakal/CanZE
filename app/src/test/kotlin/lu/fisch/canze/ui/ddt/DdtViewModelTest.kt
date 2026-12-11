package lu.fisch.canze.ui.ddt

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.ddt.DdtBrowserUseCase
import lu.fisch.canze.domain.ddt.DdtData
import lu.fisch.canze.domain.ddt.DdtEcu
import lu.fisch.canze.domain.ddt.DdtItem
import lu.fisch.canze.domain.ddt.DdtReading
import lu.fisch.canze.domain.ddt.DdtRequest
import lu.fisch.canze.domain.ddt.DdtRequestUseCase
import lu.fisch.canze.domain.ddt.DdtValue
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

@OptIn(ExperimentalCoroutinesApi::class)
class DdtViewModelTest :
    ShouldSpec({
        val dispatcher = UnconfinedTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        val read = DdtRequest("Lecture Config", "220201", "620201", received = listOf(DdtItem("km", 4)))
        val write = DdtRequest("Ecriture Config", "2e0201", "6e0201", manual = true)
        val ecu = DdtEcu(
            "TdB_X10",
            EcuAddress("TdB_X10", 0x743, 0x763),
            requests = listOf(read, write),
            data = mapOf("km" to DdtData("km", bits = 16, scaled = true)),
        )

        fun viewModel(obd: FakeObdRepository = FakeObdRepository(), found: Result<DdtEcu> = Result.success(ecu)) =
            DdtViewModel({ found }, DdtBrowserUseCase(DdtRequestUseCase(obd)), dispatcher)

        should("open a definition and filter its requests") {
            val viewModel = viewModel()

            viewModel.onIntent(DdtIntent.Open("content://file"))
            viewModel.state.value.ecu shouldBe ecu

            viewModel.onIntent(DdtIntent.Filter(" ecriture"))
            viewModel.state.value.requests shouldBe listOf(write)
        }

        should("show why a file can't be opened") {
            val viewModel = viewModel(found = Result.failure(IllegalArgumentException("no CAN ids")))

            viewModel.onIntent(DdtIntent.Open("content://file"))

            viewModel.state.value.ecu.shouldBeNull()
            viewModel.state.value.loading shouldBe false
            viewModel.state.value.loadFailure shouldBe "no CAN ids"
        }

        should("read a request and keep its values") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, "50c0")] = ObdResponse.Data("50c0")
            obd.answers[FrameId(0x763, "620201")] = ObdResponse.Data("62020103e8")
            val viewModel = viewModel(obd)
            viewModel.onIntent(DdtIntent.Open("content://file"))

            viewModel.onIntent(DdtIntent.Read(read.name))

            viewModel.state.value.running.shouldBeNull()
            viewModel.state.value.readings shouldBe mapOf(read.name to DdtReading.Values(mapOf("km" to DdtValue.Number(1_000.0))))
        }

        should("format values") {
            ddtText(DdtValue.Number(15_000.0, "km")) shouldBe "15000 km"
            ddtText(DdtValue.Number(12.50)) shouldBe "12.5"
            ddtText(DdtValue.Listed(1, "On")) shouldBe "On (1)"
            ddtText(DdtValue.Raw(255, "ff")) shouldBe "0xff"
        }
    })
