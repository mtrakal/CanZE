package lu.fisch.canze.devices;

import static org.junit.Assert.assertTrue;

import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import lu.fisch.canze.actors.Ecu;
import lu.fisch.canze.actors.Ecus;
import lu.fisch.canze.actors.Frame;
import lu.fisch.canze.actors.Message;
import lu.fisch.canze.devices.transport.WifiTransport;

/**
 * Runs the real driver against a real dongle. Skipped unless ELM_ADDRESS (host:port) is set,
 * e.g. a WiFi dongle or a serial dongle exposed by tools/serial_tcp_bridge.py:
 * <pre>
 * python tools/serial_tcp_bridge.py COM6
 * ELM_ADDRESS=127.0.0.1:35001 ./gradlew :app:testFdroidDebugUnitTest --tests '*RealDongleTest'
 * </pre>
 */
public class RealDongleTest {

    private static Ecu ecu;

    @BeforeClass
    public static void setUpEcu() {
        ecu = new Ecu("Test", 0, "V", 0x7ec, 0x7e4, "TST", "", "", "", false);
        Ecus.getInstance().add(ecu);
    }

    @Test
    public void initAndRequest() {
        String address = System.getenv("ELM_ADDRESS");
        Assume.assumeNotNull(address);

        ELM327 elm = new ELM327(new WifiTransport(address));
        assertTrue("connect failed", elm.connect());
        try {
            long start = System.currentTimeMillis();
            boolean initialised = elm.initDevice(Device.TOUGHNESS_HARD);
            System.out.println("init: " + initialised + " in " + (System.currentTimeMillis() - start)
                    + " ms, problem: " + elm.getLastInitProblem());
            assertTrue("init failed: " + elm.getLastInitProblem(), initialised);

            // without a car the request has no answer; the driver must recover for the next one
            for (int i = 0; i < 2; i++) {
                start = System.currentTimeMillis();
                Message message = elm.requestIsoTpFrame(new Frame(0x7ec, 0, ecu, "622002", null));
                System.out.println("request " + i + ": " + (System.currentTimeMillis() - start) + " ms, error: "
                        + message.isError() + " " + message.getError() + ", data: " + message.getData());
            }

            start = System.currentTimeMillis();
            System.out.println("re-init: " + elm.initDevice(Device.TOUGHNESS_MEDIUM) + " in "
                    + (System.currentTimeMillis() - start) + " ms");

            StringBuilder report = new StringBuilder();
            elm.runDiagnostics(report::append);
            System.out.println("diagnostics:\n" + report);
        } finally {
            elm.disconnect();
        }
    }
}
