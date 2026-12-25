package lu.fisch.canze.domain.elmtest

import kotlinx.coroutines.delay
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse

/** What the dongle self test does, step by step (the screen turns each step into its text). */
sealed interface DongleTestStep {
    data object PollerStopping : DongleTestStep

    /** No dongle configured: the settings are loaded again. */
    data object DeviceMissing : DongleTestStep

    /** Still no dongle: the test ends here. */
    data object NoDevice : DongleTestStep

    data object Connecting : DongleTestStep

    /** The dongle is not connected: the test ends here. */
    data object NoConnection : DongleTestStep

    /** The test proper starts (the screen clears its text). */
    data object Started : DongleTestStep

    data object Initialising : DongleTestStep

    data class InitFailed(val problem: String) : DongleTestStep

    /** The last step gave the expected result. */
    data object Expected : DongleTestStep

    data object IsoTpRequest : DongleTestStep

    data object FieldMissing : DongleTestStep

    /** The ISO-TP request failed: its error. */
    data class RequestFailed(val error: String) : DongleTestStep

    data object EmptyResult : DongleTestStep

    data class UnexpectedResult(val answer: String) : DongleTestStep

    /** Free frames are not tested in the alternative fields mode. */
    data object NoFreeFrameTest : DongleTestStep

    data object FreeFrameRequest : DongleTestStep

    /** The free frame request got no answer. */
    data object NoMessage : DongleTestStep

    data object Passed : DongleTestStep

    data object DiagnosticsStarted : DongleTestStep

    data class DiagnosticsLine(val line: String) : DongleTestStep

    data object DiagnosticsDone : DongleTestStep

    data object SpeedStarted : DongleTestStep

    data class SpeedLine(val line: String) : DongleTestStep

    data object SpeedDone : DongleTestStep
}

/**
 * The dongle self test of `ElmTestActivity`: stop the poller, make sure a dongle exists and is
 * connected, initialise it, request an ISO-TP frame (cluster on a ZOE, EVC on a Spring) and a
 * free frame, then let an ELM327 report its raw answers to a series of commands and measure its speed.
 *
 * The poller stays stopped; [startPoller] when the screen goes. The speed goes to [recorder] (dongle statistics).
 */
class TestDongleUseCase(
    private val port: DongleTestPort,
    private val obd: ObdRepository,
    private val logger: Logger = AppLog,
    private val recorder: DongleSpeedRecorder? = null,
) {

    suspend operator fun invoke(report: (DongleTestStep) -> Unit) {
        report(DongleTestStep.PollerStopping)
        port.stopPoller()
        if (!ensureDevice(report) || !ensureConnected(report)) return

        test(report)

        // raw answers of the dongle, to find out why a test failed (also in the debug log)
        if (port.hasDiagnostics) {
            report(DongleTestStep.DiagnosticsStarted)
            port.runDiagnostics { line ->
                logger.d("Diagnostics: " + line.trim())
                report(DongleTestStep.DiagnosticsLine(line))
            }
            report(DongleTestStep.DiagnosticsDone)
            measureSpeed(report)
        }
    }

    fun startPoller() = port.startPoller()

    /** How fast the link is: small requests, then the whole bus (also in the debug log). */
    private fun measureSpeed(report: (DongleTestStep) -> Unit) {
        report(DongleTestStep.SpeedStarted)
        val speed = port.measureSpeed { line ->
            logger.d("Speed: " + line.trim())
            report(DongleTestStep.SpeedLine(line))
        }
        speed?.let { recorder?.record(it) }
        report(DongleTestStep.SpeedDone)
    }

    private suspend fun ensureDevice(report: (DongleTestStep) -> Unit): Boolean {
        if (port.hasDevice()) return true
        report(DongleTestStep.DeviceMissing)
        port.reloadSettings()
        // wait a bit for the device to be created
        delay(DEVICE_WAIT_MS)
        val created = port.hasDevice()
        if (!created) report(DongleTestStep.NoDevice)
        return created
    }

    private fun ensureConnected(report: (DongleTestStep) -> Unit): Boolean {
        // USB / WiFi / BLE dongles can be connected right here, Bluetooth is handled by the Bluetooth manager
        if (!port.isConnected && port.connectsItself) {
            report(DongleTestStep.Connecting)
            port.connect()
        }
        val connected = port.isConnected
        if (!connected) report(DongleTestStep.NoConnection)
        return connected
    }

    private suspend fun test(report: (DongleTestStep) -> Unit) {
        report(DongleTestStep.Started)
        report(DongleTestStep.Initialising)
        if (!port.initDevice()) {
            report(DongleTestStep.InitFailed(port.lastInitProblem))
            return
        }
        report(DongleTestStep.Expected)
        if (testIsoTp(report) && testFreeFrame(report)) report(DongleTestStep.Passed)
    }

    /** A simple ISO-TP field: TDB (cluster) on the ZOE, EVC on the Spring. */
    private suspend fun testIsoTp(report: (DongleTestStep) -> Unit): Boolean {
        report(DongleTestStep.IsoTpRequest)
        val canId = if (port.isSpring) EVC else CLUSTER
        if (!port.hasField(Integer.toHexString(canId) + "." + SOFTWARE_VERSION + ".144")) {
            report(DongleTestStep.FieldMissing)
            return false
        }
        val step = when (val answer = obd.request(FrameId(canId, SOFTWARE_VERSION), pausePoller = false)) {
            is ObdResponse.Error -> DongleTestStep.RequestFailed(answer.reason)
            is ObdResponse.Data -> checkAnswer(answer.hex) { it.startsWith(SOFTWARE_VERSION) }
        }
        report(step)
        return step == DongleTestStep.Expected
    }

    /** Free frames, except in the alternative fields mode. */
    private suspend fun testFreeFrame(report: (DongleTestStep) -> Unit): Boolean = if (port.altFieldsMode) {
        report(DongleTestStep.NoFreeFrameTest)
        true
    } else {
        requestFreeFrame(report)
    }

    /** A free frame: the parking brake. */
    private suspend fun requestFreeFrame(report: (DongleTestStep) -> Unit): Boolean {
        report(DongleTestStep.FreeFrameRequest)
        if (!port.hasField(Integer.toHexString(PARKING_BRAKE) + ".4")) {
            report(DongleTestStep.FieldMissing)
            return false
        }
        val step = when (val answer = obd.request(FrameId(PARKING_BRAKE), pausePoller = false)) {
            is ObdResponse.Error -> DongleTestStep.NoMessage
            is ObdResponse.Data -> checkAnswer(answer.hex) { !it.startsWith("-") }
        }
        report(step)
        return step == DongleTestStep.Expected
    }

    private fun checkAnswer(hex: String, expected: (String) -> Boolean): DongleTestStep = when {
        hex.isEmpty() -> DongleTestStep.EmptyResult
        !expected(hex) -> DongleTestStep.UnexpectedResult(hex)
        else -> DongleTestStep.Expected
    }

    companion object {
        /** How long to wait for the settings to create a device. */
        const val DEVICE_WAIT_MS = 500L

        /** Cluster (TDB) of a ZOE and EVC of a Spring: response id of the software version request. */
        const val CLUSTER = 0x763
        const val EVC = 0x7ec
        const val SOFTWARE_VERSION = "6180"

        /** The free frame with the parking brake. */
        const val PARKING_BRAKE = 0x4f8
    }
}
