package lu.fisch.canze.devices;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import lu.fisch.canze.actors.Ecu;
import lu.fisch.canze.actors.Ecus;
import lu.fisch.canze.actors.Frame;
import lu.fisch.canze.actors.Message;
import lu.fisch.canze.domain.logging.RecordingLogger;
import lu.fisch.canze.domain.messages.MessageLevel;
import lu.fisch.canze.domain.messages.RecordingUserMessages;
import lu.fisch.canze.domain.messages.UserMessage;

public class ELM327Test {

    private static Ecu ecu;

    @BeforeClass
    public static void setUpEcu() {
        ecu = new Ecu("Test", 0, "V", 0x7ec, 0x7e4, "TST", "", "", "", false);
        Ecus.getInstance().add(ecu);
    }

    private static FakeElmDongle withAnswers(FakeElmDongle dongle) {
        // single frame: request 2180 -> 6180 01020304
        dongle.isoTpAnswers.put("022180", new String[]{"0661800102030405"});
        // multi frame: request 2181 -> 10 bytes in a FIRST + one NEXT frame
        dongle.isoTpAnswers.put("022181", new String[]{"100A618101020304", "2105060708AAAAAA"});
        return dongle;
    }

    private static ELM327 initialised(FakeElmDongle dongle) {
        ELM327 elm = new ELM327(dongle);
        boolean initialised = elm.initDevice(Device.TOUGHNESS_HARD);
        assertTrue("init failed: " + elm.lastInitProblem + " " + dongle.receivedCommands, initialised);
        return elm;
    }

    @Test
    public void successfulInit_tellsTheUserTheDongleIsReady() {
        RecordingUserMessages messages = new RecordingUserMessages();
        ELM327 elm = new ELM327(FakeElmDongle.genuine(), new RecordingLogger(), messages);

        assertTrue(elm.initDevice(Device.TOUGHNESS_HARD));

        // a dongle message, shown only when the toast level setting includes the dongle
        assertTrue(messages.getMessages().toString(), messages.getMessages().contains(
                new UserMessage.Resource(lu.fisch.canze.R.string.message_ELMReady, MessageLevel.DONGLE)));
    }

    @Test
    public void genuineElm_initialisesAndUsesAdvancedCommands() {
        FakeElmDongle dongle = withAnswers(FakeElmDongle.genuine());
        ELM327 elm = initialised(dongle);

        Message message = elm.requestIsoTpFrame(new Frame(0x7ec, 0, ecu, "6180", null));

        assertFalse(message.getError(), message.isError());
        assertEquals("618001020304", message.getData());
        assertTrue(dongle.receivedCommands.contains("atfcsm1"));
        assertTrue(dongle.receivedCommands.contains("atcra7ec"));
        assertTrue(dongle.receivedCommands.contains("atfcsh7e4"));
    }

    @Test
    public void cheapClone_initialisesWithoutFlowControlCommands() {
        FakeElmDongle dongle = withAnswers(FakeElmDongle.cheapClone());
        initialised(dongle);

        assertTrue(dongle.receivedCommands.contains("atcaf0"));
        assertTrue(dongle.receivedCommands.contains("atsp6"));
    }

    @Test
    public void cheapClone_singleFrameWithEchoSpacesAndCrLf() {
        FakeElmDongle dongle = withAnswers(FakeElmDongle.cheapClone());
        ELM327 elm = initialised(dongle);

        Message message = elm.requestIsoTpFrame(new Frame(0x7ec, 0, ecu, "6180", null));

        assertFalse(message.getError(), message.isError());
        assertEquals("618001020304", message.getData());
        // ATCRA is not known, so the filter falls back to ATCF / ATCM, and no ATFCSH is sent
        assertTrue(dongle.receivedCommands.contains("atcf7ec"));
        assertTrue(dongle.receivedCommands.contains("atcm7ff"));
        assertFalse(dongle.receivedCommands.contains("atfcsh7e4"));
    }

    @Test
    public void cheapClone_multiFrame() {
        FakeElmDongle dongle = withAnswers(FakeElmDongle.cheapClone());
        ELM327 elm = initialised(dongle);

        Message message = elm.requestIsoTpFrame(new Frame(0x7ec, 0, ecu, "6181", null));

        assertFalse(message.getError(), message.isError());
        assertEquals("61810102030405060708", message.getData());
    }

    @Test
    public void cheapClone_freeFrameThenIsoTpResetsFilter() {
        FakeElmDongle dongle = withAnswers(FakeElmDongle.cheapClone());
        ELM327 elm = initialised(dongle);

        Message free = elm.requestFreeFrame(new Frame(0x186, 100, null, null, null));
        assertFalse(free.getError(), free.isError());
        assertEquals("123456789abcdef0", free.getData().toLowerCase());

        dongle.receivedCommands.clear();
        Message isoTp = elm.requestIsoTpFrame(new Frame(0x7ec, 0, ecu, "6180", null));
        assertFalse(isoTp.getError(), isoTp.isError());
        // ATCF/ATCM filters survive ATAR, so the ECU filter must be set again
        assertTrue(dongle.receivedCommands.contains("atcf7ec"));
    }

    @Test
    public void unknownVersionString_isAccepted() {
        FakeElmDongle dongle = withAnswers(FakeElmDongle.cheapClone());
        dongle.version = "OBDII to RS232 Interpreter";
        initialised(dongle);
    }

    @Test
    public void connectWhenAlreadyConnected_doesNotNotifyAgain() {
        final int[] connects = {0};
        ELM327.setDirectConnectionListener(new lu.fisch.canze.interfaces.BluetoothEvent() {
            @Override
            public void onBeforeConnect() {
            }

            @Override
            public void onAfterConnect(android.bluetooth.BluetoothSocket socket) {
                connects[0]++;
            }

            @Override
            public void onBeforeDisconnect(android.bluetooth.BluetoothSocket socket) {
            }

            @Override
            public void onAfterDisconnect() {
            }
        });
        try {
            FakeElmDongle dongle = FakeElmDongle.genuine();
            dongle.connected = false;
            ELM327 elm = new ELM327(dongle);

            // e.g. the USB permission broadcast and onResume both connect
            assertTrue(elm.connect());
            assertTrue(elm.connect());

            assertEquals(1, connects[0]);
        } finally {
            ELM327.setDirectConnectionListener(null);
        }
    }

    private static boolean[] connectInParallel(ELM327 elm, int callers) throws InterruptedException {
        boolean[] results = new boolean[callers];
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        Thread[] threads = new Thread[callers];
        for (int i = 0; i < callers; i++) {
            final int index = i;
            threads[i] = new Thread(() -> {
                try {
                    start.await();
                } catch (InterruptedException e) {
                    return;
                }
                results[index] = elm.connect();
            });
            threads[i].start();
        }
        start.countDown();
        for (Thread t : threads) t.join(5000);
        return results;
    }

    @Test
    public void connectWhileConnecting_waitsForTheRunningAttempt() throws InterruptedException {
        // screens, onResume and the USB permission result all ask for a connect: an absent
        // dongle must cost one timeout, not one per caller
        FakeElmDongle dongle = FakeElmDongle.genuine();
        dongle.connected = false;
        dongle.connectSucceeds = false;
        dongle.connectDelayMs = 300;
        RecordingLogger log = new RecordingLogger();
        ELM327 elm = new ELM327(dongle, log);

        boolean[] results = connectInParallel(elm, 3);

        assertEquals(1, dongle.connectCalls.get());
        for (boolean result : results) assertFalse(result);
        // the injected logger gets the device messages, at their level
        assertTrue(log.contains('I', "ELM327: connect already running"));
        assertTrue(log.contains('I', "ELM327: connect " + dongle.getName() + " > false"));
    }

    @Test
    public void hardResetFailure_restartsTheConnectionThroughTheInjectedRestart() throws InterruptedException {
        FakeElmDongle dongle = FakeElmDongle.genuine();
        dongle.connected = false; // the dongle went away: init fails
        java.util.concurrent.CountDownLatch restarted = new java.util.concurrent.CountDownLatch(1);
        RecordingUserMessages messages = new RecordingUserMessages();
        ELM327 elm = new ELM327(dongle, new RecordingLogger(), messages, restarted::countDown);

        assertFalse(elm.initDevice(Device.TOUGHNESS_HARD, 0));

        assertTrue("no restart", restarted.await(2, java.util.concurrent.TimeUnit.SECONDS));
        assertTrue(messages.getMessages().toString(), messages.getMessages().contains(
                new UserMessage.Resource(lu.fisch.canze.R.string.message_HardResetFailed, MessageLevel.DONGLE)));
    }

    @Test
    public void connectAfterAFailedAttempt_triesAgain() throws InterruptedException {
        FakeElmDongle dongle = FakeElmDongle.genuine();
        dongle.connected = false;
        dongle.connectSucceeds = false;
        ELM327 elm = new ELM327(dongle);

        assertFalse(elm.connect());
        dongle.connectSucceeds = true; // the dongle came into range
        boolean[] results = connectInParallel(elm, 2);

        assertEquals(2, dongle.connectCalls.get());
        for (boolean result : results) assertTrue(result);
    }

    @Test
    public void diagnostics_reportBothRequestStylesAndInitAgain() {
        FakeElmDongle dongle = withAnswers(FakeElmDongle.cheapClone());
        ELM327 elm = initialised(dongle);
        StringBuilder report = new StringBuilder();

        elm.runDiagnostics(report::append);

        String text = report.toString();
        assertTrue(text, text.contains("03222003: "));
        assertTrue(text, text.contains("222003: "));
        assertTrue(text, text.contains("init again: true"));
    }

    @Test
    public void noAnswerToRequest_isAnError() {
        FakeElmDongle dongle = withAnswers(FakeElmDongle.cheapClone());
        dongle.isoTpAnswers.put("022182", new String[]{"NO DATA"});
        ELM327 elm = initialised(dongle);

        Message message = elm.requestIsoTpFrame(new Frame(0x7ec, 0, ecu, "6182", null));

        assertTrue(message.isError());
    }
}
