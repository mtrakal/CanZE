package lu.fisch.canze.devices

import lu.fisch.canze.actors.Ecu
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.devices.transport.WifiTransport
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.BeforeClass
import org.junit.Test

/**
 * Runs the real driver against a real dongle. Skipped unless ELM_ADDRESS (host:port) is set,
 * e.g. a WiFi dongle or a serial dongle exposed by tools/serial_tcp_bridge.py:
 * ```
 * python tools/serial_tcp_bridge.py COM6
 * ELM_ADDRESS=127.0.0.1:35001 ./gradlew :app:testDebugUnitTest --tests '*RealDongleTest'
 * ```
 */
class RealDongleTest {
    @Test
    fun initAndRequest() {
        val address = System.getenv("ELM_ADDRESS")
        Assume.assumeNotNull(address)

        val elm = ELM327(WifiTransport(address))
        assertTrue("connect failed", elm.connect())
        try {
            var start = System.currentTimeMillis()
            val initialised = elm.initDevice(Device.TOUGHNESS_HARD)
            println(
                "init: $initialised in ${System.currentTimeMillis() - start} ms, problem: ${elm.lastInitProblem}",
            )
            assertTrue("init failed: " + elm.lastInitProblem, initialised)

            // without a car the request has no answer; the driver must recover for the next one
            repeat(2) { i ->
                start = System.currentTimeMillis()
                val message = elm.requestIsoTpFrame(Frame(0x7ec, 0, ecu, "622002", null))
                println(
                    "request $i: ${System.currentTimeMillis() - start} ms, error: " +
                        "${message.isError} ${message.getError()}, data: ${message.getData()}",
                )
            }

            start = System.currentTimeMillis()
            println("re-init: ${elm.initDevice(Device.TOUGHNESS_MEDIUM)} in ${System.currentTimeMillis() - start} ms")

            val report = StringBuilder()
            elm.runDiagnostics { report.append(it) }
            println("diagnostics:\n$report")
        } finally {
            elm.disconnect()
        }
    }

    companion object {
        private lateinit var ecu: Ecu

        @BeforeClass
        @JvmStatic
        fun setUpEcu() {
            ecu = Ecu("Test", 0, "V", 0x7ec, 0x7e4, "TST", "", "", "", false)
            Ecus.instance.add(ecu)
        }
    }
}
