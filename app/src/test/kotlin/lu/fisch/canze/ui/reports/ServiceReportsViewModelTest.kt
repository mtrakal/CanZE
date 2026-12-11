package lu.fisch.canze.ui.reports

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse
import lu.fisch.canze.domain.reports.ChargingCheckUseCase
import lu.fisch.canze.domain.reports.FakeDtcRepository
import lu.fisch.canze.domain.reports.ServiceReportsUseCase

/** A report is read on request, for a ZOE phase 1 only. */
@OptIn(ExperimentalCoroutinesApi::class)
class ServiceReportsViewModelTest :
    ShouldSpec({
        val dispatcher = UnconfinedTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        should("read the 12 V report") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x7ec, "622005")] = ObdResponse.Data("6220050514")
            val viewModel = ServiceReportsViewModel(ServiceReportsUseCase(obd), ChargingCheckUseCase(FakeDtcRepository()), Car.ZOE_R90, dispatcher)

            viewModel.onIntent(ServiceReportsIntent.Run(ReportKind.AUX))

            val state = viewModel.state.value
            state.running.shouldBeNull()
            state.aux.shouldNotBeNull().voltage shouldBe 13.0
            state.battery.shouldBeNull()
        }

        should("check the charging chain") {
            val reports = ServiceReportsUseCase(FakeObdRepository())
            val viewModel = ServiceReportsViewModel(reports, ChargingCheckUseCase(FakeDtcRepository()), Car.ZOE_R90, dispatcher)

            viewModel.onIntent(ServiceReportsIntent.Run(ReportKind.CHARGING))

            viewModel.state.value.charging.shouldNotBeNull().clean shouldBe true
        }

        should("read nothing for another car") {
            val obd = FakeObdRepository()
            val viewModel = ServiceReportsViewModel(ServiceReportsUseCase(obd), ChargingCheckUseCase(FakeDtcRepository()), Car.ZOE_PH2, dispatcher)

            viewModel.state.value.supported shouldBe false
            viewModel.onIntent(ServiceReportsIntent.Run(ReportKind.BATTERY))

            obd.requests.shouldBeEmpty()
            viewModel.state.value.battery.shouldBeNull()
        }
    })
