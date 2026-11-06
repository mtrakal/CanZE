package lu.fisch.canze.domain.dtc

/**
 * Reading and clearing the diagnostic trouble codes of one ECU at a time.
 *
 * A diagnostics screen calls [startDiagnostics] first (the poller stops, as no other request may
 * disturb the diagnostic sessions), then [read] / [clear] as often as needed, and [endDiagnostics]
 * when it closes. [read] and [clear] load the definitions of the chosen ECU in place of the car's.
 */
interface DtcRepository {

    /** The ECUs that can be queried (real, reachable ECUs of the current car). */
    fun ecus(): List<DiagnosticEcu>

    /** Stops the poller; false if no dongle is connected. */
    suspend fun startDiagnostics(): Boolean

    /** [progress] gets each step as it happens (on the IO thread), for a screen that shows a log. */
    suspend fun read(ecuMnemonic: String, progress: (DtcProgress) -> Unit = {}): DtcReadResult

    suspend fun clear(ecuMnemonic: String, progress: (DtcProgress) -> Unit = {}): DtcClearResult

    /** Loads the car's definitions again and restarts the poller. */
    suspend fun endDiagnostics()
}
