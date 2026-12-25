package lu.fisch.canze.domain.elmtest

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.withContext
import lu.fisch.canze.domain.coroutines.DispatcherProvider
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger

/** What [CheckDongleUseCase] found. */
@Immutable
sealed interface DongleCheck {
    /** The dongle did not connect. */
    data object NoConnection : DongleCheck

    /** Not an ELM327 (CanSee, the HTTP gateway): its speed is not measured. */
    data object NotElm : DongleCheck

    data class InitFailed(val problem: String) : DongleCheck

    /** The dongle works; [report] has its speed and was kept for the statistics. */
    data class Measured(val report: DongleReport) : DongleCheck
}

/**
 * The dongle check of the first start: [connect] the saved dongle, stop the poller, initialise the dongle and
 * measure its speed (about 12 s), keep the result in [recorder], start the poller again.
 */
class CheckDongleUseCase(
    private val port: DongleTestPort,
    private val recorder: DongleSpeedRecorder,
    private val dispatchers: DispatcherProvider,
    private val connect: suspend () -> Boolean,
    private val logger: Logger = AppLog,
) {
    suspend operator fun invoke(): DongleCheck {
        if (!connect()) return DongleCheck.NoConnection
        return withContext(dispatchers.io) {
            port.stopPoller()
            try {
                check()
            } finally {
                port.startPoller()
            }
        }
    }

    private fun check(): DongleCheck = when {
        !port.hasDiagnostics -> DongleCheck.NotElm
        !port.initDevice() -> DongleCheck.InitFailed(port.lastInitProblem)
        else -> port.measureSpeed { logger.d("Speed: " + it.trim()) }?.let { DongleCheck.Measured(recorder.record(it)) } ?: DongleCheck.NotElm
    }
}
