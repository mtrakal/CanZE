package lu.fisch.canze.domain.elmtest

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.test.runTest
import lu.fisch.canze.domain.logging.NoOpLogger
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

/** `ElmTestActivity`'s sequence over a mocked dongle and the fake OBD repository. */
class TestDongleUseCaseTest :
    ShouldSpec({
        fun port(connected: Boolean = true, spring: Boolean = false, elm: Boolean = false): DongleTestPort = mockk(relaxed = true) {
            every { hasDevice() } returns true
            every { isConnected } returns connected
            every { connectsItself } returns false
            every { initDevice() } returns true
            every { hasField(any()) } returns true
            every { isSpring } returns spring
            every { altFieldsMode } returns false
            every { hasDiagnostics } returns elm
        }

        fun run(port: DongleTestPort, obd: FakeObdRepository) = mutableListOf<DongleTestStep>().also { steps ->
            val useCase = TestDongleUseCase(port, obd, NoOpLogger)
            runTest { useCase { steps += it } }
        }

        val isoTp = FrameId(TestDongleUseCase.CLUSTER, TestDongleUseCase.SOFTWARE_VERSION)
        val free = FrameId(TestDongleUseCase.PARKING_BRAKE)

        should("pass with both frames answered") {
            val obd = FakeObdRepository().apply {
                answers[isoTp] = ObdResponse.Data("6180aabb")
                answers[free] = ObdResponse.Data("0102030405")
            }
            val port = port()

            run(port, obd) shouldBe listOf(
                DongleTestStep.PollerStopping,
                DongleTestStep.Started,
                DongleTestStep.Initialising,
                DongleTestStep.Expected,
                DongleTestStep.IsoTpRequest,
                DongleTestStep.Expected,
                DongleTestStep.FreeFrameRequest,
                DongleTestStep.Expected,
                DongleTestStep.Passed,
            )
            verify { port.stopPoller() }
            verify { port.hasField("763.6180.144") }
        }

        should("ask the EVC on a Spring and skip free frames with ISO-TP fields") {
            val evc = FrameId(TestDongleUseCase.EVC, TestDongleUseCase.SOFTWARE_VERSION)
            val obd = FakeObdRepository().apply { answers[evc] = ObdResponse.Data("6180aa") }
            val port = port(spring = true).also { every { it.altFieldsMode } returns true }

            run(port, obd).takeLast(3) shouldBe listOf(DongleTestStep.Expected, DongleTestStep.NoFreeFrameTest, DongleTestStep.Passed)
            obd.requests shouldBe listOf(evc)
        }

        should("stop at the first failed step, then report the raw answers and the speed of an ELM327") {
            val obd = FakeObdRepository().apply { answers[isoTp] = ObdResponse.Error("-E-ISOTP rx error:NODATA") }
            val port = port(elm = true).also {
                every { it.runDiagnostics(any()) } answers { firstArg<(String) -> Unit>()("atz: ELM327<sp>v1.5\n") }
                every { it.measureSpeed(any()) } answers {
                    firstArg<(String) -> Unit>()("small: 50/50\n")
                    null
                }
            }

            run(port, obd).drop(4) shouldBe listOf(
                DongleTestStep.IsoTpRequest,
                DongleTestStep.RequestFailed("-E-ISOTP rx error:NODATA"),
                DongleTestStep.DiagnosticsStarted,
                DongleTestStep.DiagnosticsLine("atz: ELM327<sp>v1.5\n"),
                DongleTestStep.DiagnosticsDone,
                DongleTestStep.SpeedStarted,
                DongleTestStep.SpeedLine("small: 50/50\n"),
                DongleTestStep.SpeedDone,
            )
        }

        should("report empty, unexpected and missing answers") {
            run(port(), FakeObdRepository().apply { answers[isoTp] = ObdResponse.Data("") })[5] shouldBe DongleTestStep.EmptyResult
            run(port(), FakeObdRepository().apply { answers[isoTp] = ObdResponse.Data("7f2112") })[5] shouldBe
                DongleTestStep.UnexpectedResult("7f2112")
            run(port(), FakeObdRepository().apply { answers[isoTp] = ObdResponse.Data("6180") }).takeLast(2) shouldBe
                listOf(DongleTestStep.FreeFrameRequest, DongleTestStep.NoMessage)
            run(port().also { every { it.hasField(any()) } returns false }, FakeObdRepository())[5] shouldBe DongleTestStep.FieldMissing
        }

        should("report why the dongle did not initialise") {
            val port = port().also {
                every { it.initDevice() } returns false
                every { it.lastInitProblem } returns "ELM is not responding"
            }

            run(port, FakeObdRepository()).last() shouldBe DongleTestStep.InitFailed("ELM is not responding")
        }

        should("load the settings without a dongle, connect a direct dongle") {
            val missing = port().also { every { it.hasDevice() } returns false }
            run(missing, FakeObdRepository()) shouldBe
                listOf(DongleTestStep.PollerStopping, DongleTestStep.DeviceMissing, DongleTestStep.NoDevice)
            verify { missing.reloadSettings() }

            val direct = port(connected = false).also { every { it.connectsItself } returns true }
            run(direct, FakeObdRepository()) shouldBe
                listOf(DongleTestStep.PollerStopping, DongleTestStep.Connecting, DongleTestStep.NoConnection)
            verifyOrder {
                direct.stopPoller()
                direct.connect()
            }
        }
    })
