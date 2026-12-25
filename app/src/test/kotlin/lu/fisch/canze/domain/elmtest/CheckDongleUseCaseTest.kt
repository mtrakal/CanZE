package lu.fisch.canze.domain.elmtest

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import java.io.File
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import lu.fisch.canze.data.elmtest.FileDongleReports
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.logging.NoOpLogger

/** The onboarding's dongle check, and the reports it keeps for the statistics. */
class CheckDongleUseCaseTest :
    ShouldSpec({
        val info = DongleReportInfo("0.0.9", car = 3, connection = "ELM327Ble", dongleName = "IOS-Vlink", phone = "Xiaomi 24129PN74G", androidSdk = 36)

        fun speed(frames: Int = 8000) = DongleSpeed(
            link = "BLE",
            elmVersion = "ELM327 v2.2",
            description = "OBDII to RS232 Interpreter",
            small = SmallSpeed(requests = 50, answered = 50, ms = 1100, bytes = 850),
            withoutSpaces = BusSpeed(spaces = false, frames = frames, bytes = frames * 18, ms = 5000, bufferFull = false),
            withSpaces = BusSpeed(spaces = true, frames = frames, bytes = frames * 25, ms = 5000, bufferFull = false),
            limit = SpeedLimit.KEEPS_UP,
        )

        fun reports() = FileDongleReports(File.createTempFile("dongle", ".json").apply { delete() }, NoOpLogger)

        fun port(elm: Boolean = true, init: Boolean = true): DongleTestPort = mockk(relaxed = true) {
            every { hasDiagnostics } returns elm
            every { initDevice() } returns init
            every { lastInitProblem } returns "no prompt"
            every { measureSpeed(any()) } returns speed()
        }

        fun check(port: DongleTestPort, reports: DongleReports, connected: Boolean = true): DongleCheck {
            var result: DongleCheck? = null
            runTest {
                val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
                result = CheckDongleUseCase(port, DongleSpeedRecorder(reports, { info }) { 42 }, dispatchers, { connected }, NoOpLogger)()
            }
            return checkNotNull(result)
        }

        should("measure the dongle with the poller stopped, keep the report and start the poller again") {
            val port = port()
            val reports = reports()

            val result = check(port, reports)

            result shouldBe DongleCheck.Measured(DongleReport(42, info, speed()))
            reports.list() shouldBe listOf(DongleReport(42, info, speed()))
            verifyOrder {
                port.stopPoller()
                port.initDevice()
                port.measureSpeed(any())
                port.startPoller()
            }
        }

        should("say why nothing was measured") {
            check(port(), reports(), connected = false) shouldBe DongleCheck.NoConnection
            check(port(elm = false), reports()) shouldBe DongleCheck.NotElm
            val port = port(init = false)
            check(port, reports()) shouldBe DongleCheck.InitFailed("no prompt")
            verify(exactly = 0) { port.measureSpeed(any()) }
            verify { port.startPoller() }
        }

        should("keep the reports in the file, newest first, and drop the sent ones") {
            val file = File.createTempFile("dongle", ".json")
            val reports = FileDongleReports(file, NoOpLogger)
            reports.add(DongleReport(1, info, speed(100)))
            reports.add(DongleReport(2, info, speed(200)))

            val again = FileDongleReports(file, NoOpLogger)
            again.list().map { it.timeMs } shouldBe listOf(2L, 1L)
            again.list().first().speed.withoutSpaces.frames shouldBe 200
            again.list().first().schema shouldBe DongleReport.SCHEMA

            again.removeUpTo(1)
            FileDongleReports(file, NoOpLogger).list().map { it.timeMs } shouldBe listOf(2L)
            file.readText() shouldContain "\"schema\":${DongleReport.SCHEMA}"
            file.delete()
        }
    })
