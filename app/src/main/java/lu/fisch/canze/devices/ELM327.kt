/*
    CanZE
    Take a closer look at your ZE car

    Copyright (C) 2015 - The CanZE Team
    http://canze.fisch.lu

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or any
    later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package lu.fisch.canze.devices;

import java.io.IOException;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import lu.fisch.canze.R;
import lu.fisch.canze.activities.MainActivity;
import lu.fisch.canze.actors.Frame;
import lu.fisch.canze.actors.Message;
import lu.fisch.canze.bluetooth.BluetoothManager;
import lu.fisch.canze.devices.transport.BluetoothTransport;
import lu.fisch.canze.devices.transport.ElmTransport;
import lu.fisch.canze.interfaces.BluetoothEvent;

/**
 * Created by robertfisch on 07.09.2015.
 * Main loop fir ELM
 */
public class ELM327 extends Device {

    // Implementation of requestFreeFrame and requestIsotpFrame for the eLM327 style KONNWEI and
    // comparable drivers. Note that all ISOTP handling is done in this driver, as well as the
    // low level serial command interface.

    // Note that the output of the driver is an object of the type Message

    // This is a fairly complex driver dealing with subtle intricacies and it's better not touched
    // without extensive testing afterwards. Any assumpion may safely be considered wrong ;-)

    // The driver is transport agnostic: Bluetooth, USB and WiFi dongles all go through an
    // ElmTransport. It is also tolerant to the many ELM327 clones that do not implement the full
    // command set: only ATCAF0 and ATSP6 are mandatory, everything else degrades gracefully.

    // define the Timeout we may wait to get an answer
    private static final int DEFAULT_TIMEOUT = 500;
    private static final int MINIMUM_TIMEOUT = 100;
    // AT commands are answered with OK<cr>> by real ELMs, but some clones are slow
    private static final int AT_TIMEOUT = 1000;
    // ATZ takes about 1s on real ELMs, some clones need more
    private static final int RESET_TIMEOUT = 3000;
    private int generalTimeout = DEFAULT_TIMEOUT;
    // define End Of Message for this type of reader
    private static final char EOM1 = '\r';
    private static final char EOM2 = '>';
    private static final char EOM3 = '?';

    private static final int AT_OK = 0;
    private static final int AT_UNSUPPORTED = 1;
    private static final int AT_NO_ANSWER = 2;

    private static final Pattern VERSION_PATTERN = Pattern.compile("[Vv]\\s?(\\d)\\.(\\d)");

    private final ElmTransport transport;

    private boolean deviceIsInitialized = false;

    private int lastId = 0; // used to skip sending unneeded commands
    private boolean lastCommandWasFreeFrame = false; // ditto

    // capabilities, detected during init. Clones often lack some of these
    private boolean craSupported = true;           // ATCRA, else ATCF + ATCM
    private boolean flowControlSupported = true;   // ATFCSH / ATFCSD / ATFCSM
    private boolean cpSupported = true;            // ATCP (29 bit priority)

    // listener for transports that are not managed by the BluetoothManager (USB, WiFi)
    private static BluetoothEvent directConnectionListener = null;

    public ELM327() {
        this(new BluetoothTransport());
    }

    public ELM327(ElmTransport transport) {
        this.transport = transport;
    }

    public static void setDirectConnectionListener(BluetoothEvent listener) {
        directConnectionListener = listener;
    }

    /* ----------------------------------------------------------------
     * Connection
     \ -------------------------------------------------------------- */

    @Override
    public boolean usesBluetoothManager() {
        return transport instanceof BluetoothTransport;
    }

    @Override
    public boolean isConnected() {
        return transport.isConnected();
    }

    @Override
    public synchronized boolean connect() {
        if (usesBluetoothManager()) return isConnected();
        // e.g. the USB permission result and onResume both connect: init the device only once
        if (isConnected()) return true;
        if (directConnectionListener != null) directConnectionListener.onBeforeConnect();
        boolean connected = transport.connect();
        MainActivity.debug("ELM327: connect " + transport.getName() + " > " + connected);
        if (directConnectionListener != null) {
            if (connected) directConnectionListener.onAfterConnect(null);
            else directConnectionListener.onAfterDisconnect();
        }
        return connected;
    }

    @Override
    public void disconnect() {
        transport.disconnect();
        if (!usesBluetoothManager() && directConnectionListener != null)
            directConnectionListener.onAfterDisconnect();
    }

    /* ----------------------------------------------------------------
     * Initialisation
     \ -------------------------------------------------------------- */

    protected boolean initDevice(int toughness, int retries) {
        if (initDevice(toughness)) return true;
        while (retries-- > 0) {
            MainActivity.debug("ELM327: flushWithTimeout");
            flushWithTimeout(500);
            MainActivity.debug("ELM327: initDevice(" + toughness + "), " + retries + " retries left");
            if (initDevice(toughness)) return true;
        }
        MainActivity.toast(MainActivity.TOAST_ELM, R.string.message_HardResetFailed);
        MainActivity.debug("ELM327: Hard reset failed, restarting connection ...");

        ///----- WE ARE HERE INSIDE THE POLLER THREAD, SO
        ///----- JOINING CAN'T WORK!

        // ... but we don't want the next request to happen,
        // so we need to stop the poller here anyway, but
        // DO NOT JOIN IT!
        setPollerActive(false);

        (new Thread(new Runnable() {
            @Override
            public void run() {
                // -- give up and restart the connection
                // stop the connection without resetting the registered fields
                MainActivity.debug("ELM327: stopBluetooth (via MainActivity)");
                MainActivity.getInstance().stopBluetooth(false);
                // restart the connection without reloading all settings
                MainActivity.debug("ELM327: reloadBluetooth (via MainActivity)");
                MainActivity.getInstance().reloadBluetooth(false);
            }
        })).start();

        return false;
    }

    public synchronized boolean initDevice(int toughness) {

        MainActivity.debug("ELM327: initDevice (" + toughness + ") over " + transport.getName());

        String response;

        lastInitProblem = "";

        // ensure the dongle header field is set again
        lastId = 0;
        lastCommandWasFreeFrame = false;

        // extremely soft, just clear the global error condition
        if (toughness == TOUGHNESS_NONE) {
            deviceIsInitialized = true;
            return deviceIsInitialized;
        }

        if (!transport.isConnected()) {
            lastInitProblem = "Not connected (" + transport.getName() + ")";
            MainActivity.debug("ELM327: " + lastInitProblem);
            return false;
        }

        deviceIsInitialized = false;

        killCurrentOperation();

        // Reset the dongle. Many clones do not implement ATWS (or answer it with garbage), and
        // ATZ takes longer than a single line timeout, so wait for the prompt in both cases.
        if (toughness == TOUGHNESS_HARD) {
            response = sendAndWaitForPrompt("atz", RESET_TIMEOUT);
            if (response.trim().isEmpty()) response = sendAndWaitForPrompt("atws", RESET_TIMEOUT);
        } else if (toughness == TOUGHNESS_MEDIUM) {
            response = sendAndWaitForPrompt("atws", RESET_TIMEOUT);
            if (response.trim().isEmpty()) response = sendAndWaitForPrompt("atz", RESET_TIMEOUT);
        } else { // TOUGHNESS_WEAK
            response = sendAndWaitForPrompt("atd", AT_TIMEOUT);
        }
        // some clones answer the reset with an empty line only. ATI must always give a version
        if (!response.toUpperCase().contains("ELM") && !VERSION_PATTERN.matcher(response).find()) {
            String ati = sendAndWaitForPrompt("ati", AT_TIMEOUT);
            if (!ati.trim().isEmpty()) response = ati;
        }
        MainActivity.debug("ELM327: version: [" + printable(response) + "]");

        response = response.trim();
        if (response.isEmpty()) {
            lastInitProblem = "ELM is not responding (toughness = " + toughness + ", " + transport.getName() + ")";
            MainActivity.toast(MainActivity.TOAST_ELM, lastInitProblem);
            return false;
        }

        // ***** CanZE version *******************************************************************
        // ate0         (no echo. At this point, echo is still on (except when atd was issued), so
        //              we still need to absorb the echoed command. After this point, echo is
        //              finally off so we can safely check for OK messages. If the app starts
        //              responding with toasts showing the responses in brackets equal to the
        //              commands, somehow the echo was not executed. so maybe we need to check for
        //              that specific condition in the next command.)
        // ats0         (no spaces)
        // atsp6        (CAN 500K 11 bit)
        // atat1        (auto timing)
        // atcaf0       (no formatting)
        // atfcsh77b    (flow control response ID to 77b. This is needed to be able to set the flow
        //               control response. Any ID would be fine
        // atfcsd300010 (the flow control response data to 300010 (flow control, clear to send,
        //               all frames, 16 ms wait between frames. Note that it is not possible to let
        //               the ELM request each frame as the Altered Flow Control only responds to a
        //               FRST, not a NEXT)
        // atfcsm1 (flow control mode 1: ID and data suplied)

        // ***** DDT4ALL version *****************************************************************
        // ate1         (echo on) ==> we don't do this
        // ats0         (no spaces)
        // ath0         (headers off = default)
        // atl0         (Linefeeds off)
        // atal         (allow long messages)
        // atcaf0       (no formatting)
        //              Here they stop initialization and do the remainder per ECU.
        //              We do ATSH and ATFCSH too per request (since we constantly switch ECU's,
        //              (we can optimize that, remember last ECU), however they also do flow control
        //              initialisation and bus speed, per ECU, which we prefer to do here.
        //              We also skip ATCRA (see comments at freeframe)
        // atfcsh77b    (flow control response ID to 77b. This is needed to be able to set the flow
        //               control response. Any ID would be fine
        // atfcsd300000 (the flow control response data to 300010 (flow control, clear to send,
        //               all frames, no wait between frames. Note that it is not possible to let
        //               the ELM request each frame as the Altered Flow Control only responds to a
        //               FRST, not a NEXT)
        // atsp6        (CAN 500K 11 bit) ==> might need to change that if we want to support
        //               pin re-assignment to ie the MM bus

        // ***** Clone tolerance *****************************************************************
        // Cheap clones (and some "v2.x" firmwares) answer "?" to commands they do not know.
        // Echo, spaces, linefeeds and headers are handled by the parser, so these are optional.
        // Without custom flow control the ELM uses its default flow control, which works for
        // ECUs that respond on request ID + 8. Only ATCAF0 (raw ISO-TP) and ATSP6 are a must.

        for (String command : new String[]{"ate0", "ats0", "ath0", "atl0", "atal"}) {
            if (sendAt(command) != AT_OK)
                MainActivity.debug("ELM327: optional command " + command + " not supported, continuing");
        }

        if (sendAt("atcaf0") != AT_OK) {
            lastInitProblem = "atcaf0 command problem (dongle does not support raw CAN frames)";
            MainActivity.toast(MainActivity.TOAST_ELM, lastInitProblem);
            return false;
        }

        flowControlSupported = sendAt("atfcsh77b") == AT_OK
                && sendAt("atfcsd300000") == AT_OK
                && sendAt("atfcsm1") == AT_OK;
        if (!flowControlSupported) {
            sendAt("atfcsm0"); // back to default flow control, in case only part of it got set
            MainActivity.debug("ELM327: custom flow control not supported, using ELM default flow control");
        }

        if (sendAt("atsp6") != AT_OK) {
            lastInitProblem = "atsp6 command problem";
            MainActivity.toast(MainActivity.TOAST_ELM, lastInitProblem);
            return false;
        }

        // assume the best, these are re-detected on first use
        craSupported = true;
        cpSupported = true;

        if (toughness == TOUGHNESS_HARD) {
            toastVersion(response);
        }

        deviceIsInitialized = true;
        return deviceIsInitialized;
    }

    private void toastVersion(String response) {
        String upper = response.toUpperCase();
        Matcher matcher = VERSION_PATTERN.matcher(response);
        int elmVersion = matcher.find() ? Integer.parseInt(matcher.group(1)) * 10 + Integer.parseInt(matcher.group(2)) : 0;
        MainActivity.debug("ELM327: version " + elmVersion + ", flow control " + flowControlSupported);

        if (upper.contains("INNOCAR")) {
            MainActivity.toast(MainActivity.TOAST_ELM, R.string.message_ELM8015Ready);
        } else if (elmVersion == 13) {
            MainActivity.toast(MainActivity.TOAST_ELM, R.string.message_ELM13Ready);
        } else if (elmVersion == 14) {
            MainActivity.toast(MainActivity.TOAST_ELM, R.string.message_ELM14Ready);
        } else if (elmVersion == 15 && flowControlSupported) {
            MainActivity.toast(MainActivity.TOAST_ELM, R.string.message_ELMReady);
        } else if (flowControlSupported) {
            // a v2.x or unknown version that passed initialisation: most likely a clone, but it
            // does the job. Do not set lastInitProblem, as it did work
            MainActivity.toast(MainActivity.TOAST_ELM, MainActivity.getStringSingle(R.string.message_ELMReady) + " [" + response.replace("\r", " ").trim() + "]");
        } else {
            lastInitProblem = MainActivity.getStringSingle(R.string.message_ELMUnknown);
            MainActivity.toast(MainActivity.TOAST_ELM, lastInitProblem + " (no custom flow control)");
        }
    }

    /* ----------------------------------------------------------------
     * Low level communication
     \ -------------------------------------------------------------- */

    private void killCurrentOperation() {
        // ensure any running operation is stopped
        // sending a return might restart the last command. Bad plan.
        sendNoWait("x");
        // discard everything that still comes in
        flushWithTimeoutCore(200, '\0');
        // if a command was running, it is interrupted now and the ELM is waiting for a command.
        // However, if there was no command running, the x in the buffer will screw up the next
        // command. There are two possibilities: Sending a Backspace and hope for the best, or
        // sending x <CR> and being sure the ELM will report an unknown command (prompt a ? mark),
        // as it will be processing either x <CR> or xx <CR>. We choose the latter and discard
        // the ? anser
        sendNoWait("x\r");
        if (!flushWithTimeoutCore(500, '\0')) {
            MainActivity.debug("ELM327: KillCurrentOperation unable to flush after x");
        }
    }

    private void flushWithTimeout(int timeout) {
        flushWithTimeout(timeout, '\0');
    }

    private void flushWithTimeout(int timeout, char eom) {
        if (flushWithTimeoutCore(timeout, eom)) return;
        killCurrentOperation();
    }

    private boolean flushWithTimeoutCore(int timeout, char eom) {
        // empty incoming buffer
        // just make sure there is no previous response
        // the ELM might be in a mode where it is spewing out data, and that might put this
        // method in an endless loop. If there are more than 100 character flushed, return false
        // this should normally be followed by a failure and thus device re-initialisation

        int count = 100;

        try {
            // fast track, don't use expensive calendar.....
            if (timeout == 0) {
                while (transport.isConnected() && transport.available() > 0) {
                    transport.read();
                    if (count-- == 0) return false;
                }
            } else {
                long end = System.currentTimeMillis() + timeout;
                while (System.currentTimeMillis() < end) {
                    // read a byte
                    if (!transport.isConnected()) return false;
                    if (transport.available() > 0) {
                        // absorb the characters
                        while (transport.available() > 0) {
                            int c = transport.read();
                            if (c == (int) eom) return true;
                            if (count-- == 0) return false;

                        }
                        // restart the timer
                        end = System.currentTimeMillis() + timeout;
                    } else {
                        // let the system breath if there was no data
                        Thread.sleep(5);
                    }
                }
            }
        } catch (IOException | InterruptedException e) {
            // ignore
        }
        return true;
    }

    /**
     * Send an AT command and classify the answer.
     */
    private int sendAt(String command) {
        String response = "";
        for (int i = 2; i > 0; i--) {
            response = sendAndWaitForPrompt(command, AT_TIMEOUT).toUpperCase();
            if (response.contains("OK")) return AT_OK;
            // unknown command. Retry once, the ? might have been caused by garbage in the buffer
            if (response.contains("?") && i == 1) {
                MainActivity.debug("ELM327: [" + command + "] not supported by dongle");
                return AT_UNSUPPORTED;
            }
        }
        MainActivity.debug("ELM327.sendAt c:" + command + " res:" + printable(response));
        return response.contains("?") ? AT_UNSUPPORTED : AT_NO_ANSWER;
    }

    private boolean initCommandExpectOk(String command) {
        if (sendAt(command) == AT_OK) return true;
        MainActivity.toast(MainActivity.TOAST_ELM, "Error [" + command + "]");
        return false;
    }

    private void sendNoWait(String command) {
        if (!transport.isConnected()) return;
        if (command != null) {
            transport.write(command);
        }
    }

    /**
     * Send a command and read everything up to the ELM prompt (>). Used for AT commands and
     * resets, where the answer may contain an echo, empty lines and several text lines. Once an
     * OK or ? is in, only a short grace period is given for the prompt, as some clones are sloppy
     * with it.
     *
     * @return the answer without prompt, line ends normalized to \r. Empty on no answer at all.
     */
    private String sendAndWaitForPrompt(String command, int timeout) {
        if (!transport.isConnected()) return "";

        flushWithTimeout(10, '>');
        transport.write(command + "\r");
        MainActivity.debug("Send > " + command);

        StringBuilder readBuffer = new StringBuilder();
        long end = System.currentTimeMillis() + timeout;
        boolean finalAnswerSeen = false;
        try {
            while (System.currentTimeMillis() < end) {
                if (transport.available() > 0) {
                    int data = transport.read();
                    if (data == -1) continue;
                    char ch = (char) data;
                    if (ch == '>') {
                        // the ELM always answers something before its prompt, so a prompt
                        // without anything before it is a stale one from the previous command
                        if (readBuffer.toString().trim().isEmpty()) continue;
                        MainActivity.debug("Recv < " + printable(readBuffer.toString()));
                        return readBuffer.toString();
                    }
                    if (ch == '\n') ch = '\r';
                    if (ch == 0) continue; // some clones send NUL bytes
                    readBuffer.append(ch);
                    if (readBuffer.length() > 1000) break; // babbling, give up
                    if (!finalAnswerSeen && (ch == '\r' || ch == '?')) {
                        String upper = readBuffer.toString().toUpperCase();
                        if (upper.contains("OK") || upper.contains("?")) {
                            finalAnswerSeen = true;
                            end = Math.min(end, System.currentTimeMillis() + 200);
                        }
                    }
                } else {
                    Thread.sleep(5);
                }
            }
        } catch (IOException | InterruptedException e) {
            // ignore
        }
        MainActivity.debug("ELM327: no prompt for [" + command + "] [" + printable(readBuffer.toString()) + "]");
        return readBuffer.toString();
    }

    /**
     * Send a command (or nothing if command is null) and read answerLinesCount non empty lines.
     * Empty lines, echoed commands and stale prompts are skipped, spaces are removed. A prompt
     * after data means the ELM is done, so we stop even if we got less lines than expected.
     *
     * @return the lines, each terminated by \r. Empty on timeout.
     */
    private String sendAndWaitForAnswer(String command, int answerLinesCount) {

        int maxLengthCounter = 8192; // char = nibble. ISO-TP can be up to 4095 bytes

        if (!transport.isConnected()) return "";

        if (command != null) {
            flushWithTimeout(10, '>');
            // send the command
            transport.write(command + "\r");
        }

        MainActivity.debug("Send > " + command);

        int linesToGo = Math.max(1, answerLinesCount);
        StringBuilder readBuffer = new StringBuilder();
        StringBuilder line = new StringBuilder();
        // wait for answer
        // slow links (BLE) need more time before the first byte arrives
        long end = System.currentTimeMillis() + generalTimeout + transport.extraLatency();
        boolean timedOut = false;
        boolean stop = false;
        try {
            while (!stop && !timedOut) {
                if (transport.isConnected() && transport.available() > 0) {
                    int data = transport.read();
                    if (data != -1) {
                        char ch = (char) data;
                        if (ch == '\n') ch = '\r';
                        if (ch == EOM1 || ch == EOM2 || ch == EOM3) {
                            if (ch == EOM3) line.append(ch);
                            String content = line.toString().replace(" ", "").trim();
                            line.setLength(0);
                            if (!content.isEmpty() && !isEcho(content, command)) {
                                readBuffer.append(content).append(EOM1);
                                if (--linesToGo <= 0) {
                                    stop = true;
                                } else {
                                    end = System.currentTimeMillis() + generalTimeout; // restart the timeout
                                }
                            }
                            // a prompt with data in means the ELM is done. A prompt without data is
                            // a stale one from the previous command (slow dongle), ignore it
                            if (ch == EOM2 && readBuffer.length() > 0) stop = true;
                        } else if (ch != 0) {
                            line.append(ch);
                            if (--maxLengthCounter <= 0)
                                timedOut = true; // well, this is a timed"In", as in, too many characters
                        }
                    }
                } else {
                    // let the system breath if there was no data
                    Thread.sleep(5);
                }

                if (System.currentTimeMillis() > end) {
                    timedOut = true;
                }
            }
        } catch (IOException | InterruptedException e) {
            // ignore
        }

        // set the flag that a timeout has occurred. someThingWrong can be inspected anywhere, but we reset the device after a full filter has been run
        if (timedOut) {
            MainActivity.toast(MainActivity.TOAST_ELM, "Timeout on [" + command + "] [" + printable(readBuffer + line.toString()) + "]");
            MainActivity.debug("ELM327: sendAndWaitForAnswer > timed out on [" + command + "] [" + printable(readBuffer + line.toString()) + "]");
            return ("");
        }

        MainActivity.debug("Recv < " + readBuffer);
        return readBuffer.toString();
    }

    private static boolean isEcho(String content, String command) {
        return command != null && content.equalsIgnoreCase(command.replace(" ", ""));
    }

    private static String printable(String s) {
        return s.replace("\r", "<cr>").replace(" ", "<sp>");
    }

    /* ----------------------------------------------------------------
     * Diagnostics
     \ -------------------------------------------------------------- */

    private static final int DIAG_REQUEST_TIMEOUT = 3000;
    private static final int DIAG_MONITOR_TIME = 2000;

    /**
     * Raw dongle diagnostics for the ELM test screen: does the dongle see traffic on the bus, and
     * does the EVC answer the CanZE way (raw ISO-TP frames, ATCAF0) and the standard way (ATCAF1,
     * the dongle builds the frames, as most other apps do)? All answers are reported as they are.
     * The poller must be stopped. The dongle is initialised again at the end.
     */
    public synchronized void runDiagnostics(Consumer<String> report) {
        diag(report, "atz", RESET_TIMEOUT);
        for (String command : new String[]{"ate0", "atl0", "ats1", "ath1", "ati", "atrv", "atsp6", "atdp", "atcs"})
            diag(report, command, AT_TIMEOUT);

        report.accept("--- bus traffic (atma " + DIAG_MONITOR_TIME + " ms)\n");
        flushWithTimeout(10, '>');
        sendNoWait("atma\r");
        String traffic = readUntilPrompt(DIAG_MONITOR_TIME, 1500);
        // any character stops the monitor
        sendNoWait("x");
        traffic += readUntilPrompt(AT_TIMEOUT, 1000);
        report.accept("atma: " + printable(traffic) + "\n");
        diag(report, "atcs", AT_TIMEOUT);

        report.accept("--- EVC, CanZE way (atcaf0, custom flow control)\n");
        for (String command : new String[]{"atcaf0", "atsh7e4", "atcra7ec", "atfcsh7e4", "atfcsd300000", "atfcsm1"})
            diag(report, command, AT_TIMEOUT);
        diagRequest(report, "03222003");

        report.accept("--- EVC, standard way (atcaf1)\n");
        diag(report, "atfcsm0", AT_TIMEOUT);
        diag(report, "atcaf1", AT_TIMEOUT);
        diagRequest(report, "222003");

        report.accept("--- standard way, no receive filter (any ECU)\n");
        diag(report, "atar", AT_TIMEOUT);
        diagRequest(report, "222003");
        diag(report, "atcs", AT_TIMEOUT);

        report.accept("--- init again: " + initDevice(TOUGHNESS_HARD) + "\n");
    }

    private void diag(Consumer<String> report, String command, int timeout) {
        report.accept(command + ": " + printable(sendAndWaitForPrompt(command, timeout).trim()) + "\n");
    }

    private void diagRequest(Consumer<String> report, String command) {
        String answer = sendAndWaitForPrompt(command, DIAG_REQUEST_TIMEOUT);
        if (answer.trim().isEmpty()) {
            // a clone may wait for the bus forever: stop it so the next command is understood
            sendNoWait("x");
            answer = "(no answer in " + DIAG_REQUEST_TIMEOUT + " ms) " + readUntilPrompt(AT_TIMEOUT, 1000);
        }
        report.accept(command + ": " + printable(answer.trim()) + "\n");
    }

    /**
     * Read whatever comes in until the prompt, the timeout or maxLength characters.
     */
    private String readUntilPrompt(int timeout, int maxLength) {
        StringBuilder readBuffer = new StringBuilder();
        long end = System.currentTimeMillis() + timeout;
        try {
            while (System.currentTimeMillis() < end && readBuffer.length() < maxLength) {
                if (transport.available() > 0) {
                    int data = transport.read();
                    if (data == -1) continue;
                    char ch = (char) data;
                    if (ch == '>') break;
                    if (ch == '\n') ch = '\r';
                    if (ch != 0) readBuffer.append(ch);
                } else {
                    Thread.sleep(5);
                }
            }
        } catch (IOException | InterruptedException e) {
            // ignore
        }
        return readBuffer.toString();
    }

    /**
     * Only accept frames from the given id. ATCRA if supported, else the older filter/mask pair.
     */
    private boolean setReceiveFilter(String idHex) {
        if (craSupported) {
            int result = sendAt("atcra" + idHex);
            if (result == AT_OK) return true;
            if (result != AT_UNSUPPORTED) return false;
            MainActivity.debug("ELM327: ATCRA not supported, falling back to ATCF/ATCM");
            craSupported = false;
        }
        String mask = idHex.length() > 3 ? "1fffffff" : "7ff";
        return sendAt("atcf" + idHex) == AT_OK && sendAt("atcm" + mask) == AT_OK;
    }

    /* ----------------------------------------------------------------
     * Frame requests
     \ -------------------------------------------------------------- */

    @Override
    public void clearFields() {
        super.clearFields();
        //fieldIndex=0;
    }

    @Override
    public synchronized Message requestFreeFrame(Frame frame) {

        if (!deviceIsInitialized) {
            return new Message(frame, "-E-Re-initialisation needed", true);
        }

        String hexData;

        // ensure the ATCRA filter is reset in the next NON free frame request
        lastCommandWasFreeFrame = true;

        // EML needs the filter to be 3 hex symbols and contains the from CAN id of the ECU.
        // getFromIdHex returns 3 chars for 11 bit id, and 8 bits for a 29 bit id
        String emlFilter = frame.getFromIdHex();

        MainActivity.debug("ELM327: requestFreeFrame: filter " + emlFilter);
        if (!setReceiveFilter(emlFilter))
            return new Message(frame, "-E-Problem sending atcra command", true);

        // atma     (wait for one answer line)
        generalTimeout = (int) (frame.getInterval() * intervalMultiplicator + 50);
        if (generalTimeout < MINIMUM_TIMEOUT) generalTimeout = MINIMUM_TIMEOUT;
        MainActivity.debug("ELM327: requestFreeFrame > TIMEOUT = " + generalTimeout);

        // wait for the first line
        hexData = sendAndWaitForAnswer("atma", 1);

        MainActivity.debug("ELM327: requestFreeFrame > hexData = [" + hexData + "]");
        // the dongle starts babbling now. sendAndWaitForAnswer should stop at the first full line
        // ensure any running operation is stopped
        // sending a return might restart the last command. Bad plan.
        sendNoWait("x");
        // let it settle down, the ELM should indicate STOPPED then prompt >
        flushWithTimeout(100, '>');
        generalTimeout = DEFAULT_TIMEOUT;

        // atar     (clear filter)
        // AM has suggested the atar might not be neccesary as it might only influence cra filters and they are always set
        // however, make sure proper flushing is done
        // if cra does influence ISO-TP requests, an small optimization might be to only sending an atar when switching from free
        // frames to isotp frames.
        // if (!initCommandExpectOk("atar")) someThingWrong |= true;

        hexData = hexData.trim();
        if (hexData.isEmpty())
            return new Message(frame, "-E-data empty", true);
        else if (!isHex(hexData))
            return new Message(frame, "-E-unexpected answer:" + hexData, true);
        else
            return new Message(frame, hexData, false);
    }

    @Override
    public synchronized Message requestIsoTpFrame(Frame frame) {

        if (!deviceIsInitialized) {
            return new Message(frame, "-E-Re-initialisation needed", true);
        }

        String hexData;
        int len;

        // PERFORMANCE ENHANCEMENT: only send ATAR if coming from a free frame
        if (lastCommandWasFreeFrame) {
            if (craSupported) {
                // atar     (clear filter set by free frame capture method)
                if (!initCommandExpectOk("atar")) {
                    return new Message(frame, "-E-Problem sending atar command", true);
                }
            } else {
                // the ATCF/ATCM filter is not cleared by ATAR, so force setting the ECU filter again
                lastId = 0;
            }
            lastCommandWasFreeFrame = false;
        }

        // PERFORMANCE ENHANCEMENT II: lastId contains the CAN id of the previous ISO-TP command. If
        // the current ID is the same, no need to re-address that ECU. Even if different ECU but
        // same id length, no change 11/29 bit mode needed either.
        // (re)enabled after 1.54 release
        // lastId = 0;
        if (lastId != frame.getFromId()) {
            // IIa: 11/29 bit mode change only if needed
            if (frame.isExtended()) {
                if (lastId < 0x1000) {
                    // switch to 29 bit
                    if (!initCommandExpectOk("atsp7"))
                        return new Message(frame, "-E-Problem sending atsp7 command", true);
                    // set prio using AT CP
                    if (cpSupported) {
                        int result = sendAt("atcp" + frame.getToIdHexMSB());
                        if (result == AT_UNSUPPORTED) cpSupported = false;
                        else if (result != AT_OK)
                            return new Message(frame, "-E-Problem sending atcp command", true);
                    }
                }
            } else {
                if (lastId >= 0x1000 || lastId == 0) { // 0 check if optimization II is disabled
                    // switch to 11 bit
                    if (!initCommandExpectOk("atsp6"))
                        return new Message(frame, "-E-Problem sending atsp6 command", true);
                }
            }

            // change ECU address
            // Set header
            if (!initCommandExpectOk("atsh" + frame.getToIdHexLSB()))
                return new Message(frame, "-E-Problem sending atsh command", true);
            // Set filter
            if (!setReceiveFilter(frame.getFromIdHex()))
                return new Message(frame, "-E-Problem sending atcra command", true);
            // Set flow control response ID
            if (flowControlSupported && !initCommandExpectOk("atfcsh" + frame.getToIdHex()))
                return new Message(frame, "-E-Problem sending atfcsh command", true);

            lastId = frame.getFromId();
        }

        // ISOTP outgoing starts here
        int outgoingLength = frame.getRequestId().length();
        String elmResponse = "";
        if (outgoingLength <= 14) {
            // SINGLE transfers up to 7 bytes. If we ever implement extended addressing (which is
            // not the same as 29 bits mode) this driver considers this simply data
            // 022104           ISO-TP single frame - length 2 - payload 2104, which means PID 21 (??), id 04 (see first tab).
            String elmCommand = "0" + (outgoingLength / 2) + frame.getRequestId();
            // send SING frame.
            elmResponse = sendAndWaitForAnswer(elmCommand, 1).replace("\r", "");
        } else {
            int startIndex = 0;
            int endIndex = 12;
            // send FRST frame.
            String elmCommand = String.format("1%03X", outgoingLength / 2) + frame.getRequestId().substring(startIndex, endIndex);
            String elmFlowResponse = sendAndWaitForAnswer(elmCommand, 1).replace("\r", "");
            startIndex = endIndex;
            if (startIndex > outgoingLength) startIndex = outgoingLength;
            endIndex += 14;
            if (endIndex > outgoingLength) endIndex = outgoingLength;
            int next = 1;
            while (startIndex < outgoingLength) {
                // prepare NEXT frame.
                elmCommand = String.format("2%01X", next) + frame.getRequestId().substring(startIndex, endIndex);
                // for the moment we ignore block size, just 1 or all. Also ignore delay
                if (elmFlowResponse.startsWith("3000")) {
                    // The receiving ECU expects all data to be sent without further flow control,
                    // the ELM still answers with at least a \n after each sent frame.
                    // Since there are no further flow control frames, we just pretent the answer
                    // of each frame is the actual answer and won't change the FlowResponse
                    elmResponse = sendAndWaitForAnswer(elmCommand, 1).replace("\r", "");
                } else if (elmFlowResponse.startsWith("30")) {
                    // The receiving ECU expects the next frame of data to be sent, and it will
                    // respond with the next flow control command, or the actual answer. We just
                    // pretent the answer of the frame is both the actual answer as wel as the next
                    // FlowResponse
                    elmFlowResponse = sendAndWaitForAnswer(elmCommand, 1).replace("\r", "");
                    elmResponse = elmFlowResponse;
                } else {
                    return new Message(frame, "-E-ISOTP tx flow Error:" + elmFlowResponse, true);
                }
                startIndex = endIndex;
                if (startIndex > outgoingLength) startIndex = outgoingLength;
                endIndex += 14;
                if (endIndex > outgoingLength) endIndex = outgoingLength;
                if (next == 15) next = 0;
                else next++;
            }
        }

        // ISOTP receiver starts here
        // clean-up if there is mess around
        elmResponse = elmResponse.trim();
        if (elmResponse.startsWith(">")) elmResponse = elmResponse.substring(1);

        // quit on error conditions (spaces are already removed by sendAndWaitForAnswer)
        if (elmResponse.isEmpty()) {
            return new Message(frame, "-E-Empty result", true);
        } else if (elmResponse.equalsIgnoreCase("CANERROR")) {
            return new Message(frame, "-E-Can Error", true);
        } else if (elmResponse.equals("?")) {
            return new Message(frame, "-E-Unknown command", true);
        } else if (!isHex(elmResponse)) {
            // NO DATA, BUFFER FULL, STOPPED, <RX ERROR, ...
            flushWithTimeout(400, '>');
            return new Message(frame, "-E-ISOTP rx error:" + elmResponse, true);
        }

        // get type (first nibble of first line)
        switch (elmResponse.substring(0, 1)) {
            case "0": // SINGLE frame
                try {
                    len = Integer.parseInt(elmResponse.substring(1, 2), 16);
                    // remove 2 nibbles (type + length)
                    hexData = elmResponse.substring(2);
                    // and we're done
                } catch (StringIndexOutOfBoundsException e) {
                    return new Message(frame, "-E-ISOTP rx unexpected length of SING frame:" + elmResponse, true);
                } catch (NumberFormatException e) {
                    return new Message(frame, "-E-ISOTP rx uninterpretable length of SING frame:" + elmResponse, true);
                }
                break;
            case "1": // FIRST frame
                try {
                    len = Integer.parseInt(elmResponse.substring(1, 4), 16);
                    // remove 4 nibbles (type + length)
                    hexData = elmResponse.substring(4);
                } catch (StringIndexOutOfBoundsException e) {
                    return new Message(frame, "-E-ISOTP rx unexpected length of FRST frame:" + elmResponse, true);
                } catch (NumberFormatException e) {
                    return new Message(frame, "-E-ISOTP rx uninterpretable length of FRST frame:" + elmResponse, true);
                }
                // calculate the # of frames to come. 6 byte are in and each of the 0x2 frames has a payload of 7 bytes
                int framesToReceive = len / 7; // read this as ((len - 6 [remaining characters]) + 6 [offset to / 7, so 0->0, 1-7->7, etc]) / 7
                // get all remaining 0x2 (NEXT) frames
                String lines0x1 = sendAndWaitForAnswer(null, framesToReceive);
                // split into lines with hex data
                String[] hexDataLines = lines0x1.split("[\\r]+");
                int next = 1;
                for (String hexDataLine : hexDataLines) {
                    // ignore empty lines
                    hexDataLine = hexDataLine.trim();
                    if (hexDataLine.length() > 2) {
                        // check the proper sequence
                        if (hexDataLine.startsWith(String.format("2%01X", next))) {
                            // cut off the first byte (type + sequence) and add to the result
                            hexData += hexDataLine.substring(2);
                        } else {
                            return new Message(frame, "-E-ISOTP rx out of sequence:" + hexDataLine, true);
                        }
                        if (next == 15) next = 0;
                        else next++;
                    }
                }
                break;
            default:  // a NEXT, FLOWCONTROL should not be received. Neither should any other string (such as NO DATA)
                flushWithTimeout(400, '>');
                return new Message(frame, "-E-ISOTP rx unexpected 1st nibble of 1st frame:" + elmResponse, true);
        }


        // There was spurious error here, that immediately sending another command STOPPED the still not entirely finished ISO-TP command.
        // It was probably still sending "OK>" or just ">". So, the next command files and if it was i.e. an atcra f a free frame capture,
        // the following ATMA immediately overwhelmed the ELM as no filter was set.
        // As a solution, added this wait for a > after an ISO-TP command.

        flushWithTimeout(400, '>');
        len *= 2;

        // Having less data than specified in length is actually an error, but at least we do not need so substr it
        // if there is more data than specified in length, that is OK (filler bytes in the last frame), so cut those away
        hexData = (hexData.length() <= len) ? hexData.trim().toLowerCase() : hexData.substring(0, len).trim().toLowerCase();

        if (hexData.isEmpty())
            return new Message(frame, "-E-ISOTP rx data empty", true);
        else
            return new Message(frame, hexData.toLowerCase(), false);
    }

    private static boolean isHex(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.digit(s.charAt(i), 16) < 0) return false;
        }
        return true;
    }

    @Override
    public void stopAndJoin() {
        super.stopAndJoin();
        // Bluetooth: as before, the BluetoothManager connects again by itself. USB / WiFi stay
        // connected: screens like the ELM test, DTC or AllData stop the poller to use the dongle
        // themselves, and nothing would reconnect it. Call disconnect() to really disconnect.
        if (usesBluetoothManager()) {
            BluetoothManager.getInstance().disconnect();
        }
    }
}
