package lu.fisch.canze.domain.reports

import lu.fisch.canze.domain.ddt.DdtAnswer
import lu.fisch.canze.domain.ddt.DdtEcu
import lu.fisch.canze.domain.ddt.DdtRequest
import lu.fisch.canze.domain.ddt.DdtRequestUseCase
import lu.fisch.canze.domain.obd.EcuAddress

/** A self-test of the instrument cluster: its output and the requests that start and stop it. */
enum class ClusterTest(val start: DdtRequest, val stop: DdtRequest) {
    /** All warning lamps on. */
    LAMPS(command("01", "01"), release("01")),

    /** The test sound of the buzzer. */
    BUZZER(command("03", "00"), release("03")),

    /** A test pattern on the display. */
    DISPLAY(command("04", "07"), release("04")),
}

/** `30 xx 20 vv`: take control of output xx with value vv (KWP2000 InputOutputControlByLocalIdentifier). */
private fun command(output: String, value: String) = DdtRequest("Commande $output", "30${output}20$value", "70$output", manual = true)

/** `30 xx 11`: give output xx back to the cluster. */
private fun release(output: String) = DdtRequest("Arret Commande $output", "30${output}11", "70$output", manual = true)

/**
 * Runs the self-tests of the ZOE phase 1 cluster (`TdB_X10_V1.12` "Commande …"): lamps, buzzer,
 * display. Nothing is stored; the cluster also takes its outputs back when the session ends.
 */
class ClusterTestUseCase(private val ddt: DdtRequestUseCase) {
    /** Starts [test]; null when the cluster took it, else why not. */
    suspend fun start(test: ClusterTest): String? {
        (ddt.startSession(CLUSTER) as? DdtAnswer.Failed)?.let { return "session: ${it.reason}" }
        return (ddt.send(CLUSTER, test.start) as? DdtAnswer.Failed)?.reason
    }

    /**
     * Gives the output of [test] back to the cluster; null when it did. The session of [start] has
     * ended by then (no tester present is sent): a car answered the bare release with `7F 30 7F`.
     */
    suspend fun stop(test: ClusterTest): String? {
        (ddt.startSession(CLUSTER) as? DdtAnswer.Failed)?.let { return "session: ${it.reason}" }
        return (ddt.send(CLUSTER, test.stop) as? DdtAnswer.Failed)?.reason
    }

    companion object {
        val CLUSTER = DdtEcu(
            name = "TDB",
            address = EcuAddress("TDB", toId = 0x743, fromId = 0x763),
            requests = ClusterTest.entries.flatMap { listOf(it.start, it.stop) },
        )
    }
}
