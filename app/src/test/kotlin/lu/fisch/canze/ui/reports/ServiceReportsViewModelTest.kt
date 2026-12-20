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
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.ddt.DdtRequestUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse
import lu.fisch.canze.domain.reports.ChargingCheckUseCase
import lu.fisch.canze.domain.reports.ClusterTest
import lu.fisch.canze.domain.reports.ClusterTestUseCase
import lu.fisch.canze.domain.reports.FakeDtcRepository
import lu.fisch.canze.domain.reports.ServiceReportsUseCase
import lu.fisch.canze.domain.reports.TcuInspectionUseCase

/** A report is read on request, for a ZOE phase 1 only. */
@OptIn(ExperimentalCoroutinesApi::class)
class ServiceReportsViewModelTest :
    ShouldSpec({
        val dispatcher = UnconfinedTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        fun viewModel(obd: FakeObdRepository, car: Car = Car.ZOE_R90) = ServiceReportsViewModel(
            ServiceReportsUseCase(obd),
            ChargingCheckUseCase(FakeDtcRepository()),
            TcuInspectionUseCase(DdtRequestUseCase(obd)),
            ClusterTestUseCase(DdtRequestUseCase(obd)),
            car,
            TestDispatcherProvider(dispatcher),
        )

        should("read the 12 V report") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x7ec, "622005")] = ObdResponse.Data("6220050514")
            val viewModel = viewModel(obd)

            viewModel.onIntent(ServiceReportsIntent.Run(ReportKind.AUX))

            val state = viewModel.state.value
            state.running.shouldBeNull()
            state.aux.shouldNotBeNull().voltage shouldBe 13.0
            state.battery.shouldBeNull()
        }

        should("check the charging chain") {
            val viewModel = viewModel(FakeObdRepository())

            viewModel.onIntent(ServiceReportsIntent.Run(ReportKind.CHARGING))

            viewModel.state.value.charging.shouldNotBeNull().clean shouldBe true
        }

        should("restart the TCU only after the confirmation") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x7da, "5101")] = ObdResponse.Data("5101")
            val viewModel = viewModel(obd)

            viewModel.onIntent(ServiceReportsIntent.RestartTcu)
            viewModel.state.value.tcuRestart shouldBe TcuRestart.Asking
            obd.requests.shouldBeEmpty()

            viewModel.onIntent(ServiceReportsIntent.ConfirmRestart)

            obd.requests.last() shouldBe FrameId(0x7da, "5101")
            viewModel.state.value.tcuRestart shouldBe TcuRestart.Done
        }

        should("stop the running cluster test before the next one") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, "50c0")] = ObdResponse.Data("50c0")
            obd.answers[FrameId(0x763, "70012001")] = ObdResponse.Data("700100")
            obd.answers[FrameId(0x763, "700111")] = ObdResponse.Data("7001")
            val viewModel = viewModel(obd)

            viewModel.onIntent(ServiceReportsIntent.StartTest(ClusterTest.LAMPS))
            viewModel.state.value.clusterTest shouldBe ClusterTest.LAMPS

            viewModel.onIntent(ServiceReportsIntent.StartTest(ClusterTest.BUZZER))

            // the stop opens the session again first
            obd.requests.drop(2).take(2) shouldBe listOf(FrameId(0x763, "50c0"), FrameId(0x763, "700111"))
            viewModel.state.value.clusterTest.shouldBeNull()
            viewModel.state.value.clusterTestFailure.shouldNotBeNull()
        }

        should("read nothing for another car") {
            val obd = FakeObdRepository()
            val viewModel = viewModel(obd, Car.ZOE_PH2)

            viewModel.state.value.supported shouldBe false
            viewModel.onIntent(ServiceReportsIntent.Run(ReportKind.BATTERY))

            obd.requests.shouldBeEmpty()
            viewModel.state.value.battery.shouldBeNull()
        }
    })
