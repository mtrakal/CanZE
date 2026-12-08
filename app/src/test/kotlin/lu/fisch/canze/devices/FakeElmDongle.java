package lu.fisch.canze.devices;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lu.fisch.canze.devices.transport.ElmTransport;

/**
 * Simulated ELM327 dongle. Can behave like a genuine ELM327 or like a cheap clone: echo that
 * cannot be switched off, spaces, CR LF line ends and "?" for commands it does not know.
 */
class FakeElmDongle implements ElmTransport {

    final List<String> receivedCommands = new ArrayList<>();
    final Set<String> unsupportedPrefixes = new HashSet<>();
    final Map<String, String[]> isoTpAnswers = new HashMap<>();
    String version = "ELM327 v1.5";
    String freeFrameLine = "123456789ABCDEF0";
    String lineEnd = "\r";
    boolean echo = true;
    boolean echoCanBeDisabled = true;
    boolean spaces = true;
    boolean spacesCanBeDisabled = true;

    private final ArrayDeque<Character> output = new ArrayDeque<>();
    private final StringBuilder input = new StringBuilder();
    private boolean monitoring = false;

    static FakeElmDongle genuine() {
        return new FakeElmDongle();
    }

    static FakeElmDongle cheapClone() {
        FakeElmDongle dongle = new FakeElmDongle();
        dongle.version = "ELM327 v2.1";
        dongle.lineEnd = "\r\n";
        dongle.echoCanBeDisabled = false;
        dongle.spacesCanBeDisabled = false;
        for (String command : new String[]{"ats0", "atl0", "atal", "atfc", "atcra", "atcp"})
            dongle.unsupportedPrefixes.add(command);
        return dongle;
    }

    boolean connected = true;
    /** like a BLE dongle out of range: connect fails after waiting */
    volatile boolean connectSucceeds = true;
    volatile long connectDelayMs = 0;
    final java.util.concurrent.atomic.AtomicInteger connectCalls = new java.util.concurrent.atomic.AtomicInteger();

    @Override
    public boolean connect() {
        connectCalls.incrementAndGet();
        if (connectDelayMs > 0) {
            try {
                Thread.sleep(connectDelayMs);
            } catch (InterruptedException e) {
                return false;
            }
        }
        connected = connectSucceeds;
        return connectSucceeds;
    }

    @Override
    public void disconnect() {
        connected = false;
    }

    @Override
    public boolean isConnected() {
        return connected;
    }

    @Override
    public synchronized int available() {
        return output.size();
    }

    @Override
    public synchronized int read() {
        Character c = output.poll();
        return c == null ? -1 : c;
    }

    @Override
    public synchronized void write(String message) {
        for (char c : message.toCharArray()) {
            if (monitoring) {
                // any character stops a monitor command
                monitoring = false;
                emit(lineEnd + "STOPPED" + lineEnd + lineEnd + ">");
                continue;
            }
            if (c == '\r') {
                handle(input.toString().trim().toLowerCase());
                input.setLength(0);
            } else {
                input.append(c);
            }
        }
    }

    @Override
    public String getName() {
        return "fake";
    }

    private void handle(String command) {
        receivedCommands.add(command);
        if (echo) emit(command + lineEnd);

        if (command.startsWith("at")) {
            if (isUnsupported(command)) {
                answer("?");
            } else if (command.equals("atz") || command.equals("atws")) {
                echo = true;
                spaces = true;
                emit(lineEnd + lineEnd);
                answer(version);
            } else if (command.equals("ati")) {
                answer(version);
            } else if (command.equals("atma")) {
                monitoring = true;
                for (int i = 0; i < 3; i++) emit(format(freeFrameLine) + lineEnd);
            } else {
                if (command.equals("ate0") && echoCanBeDisabled) echo = false;
                if (command.equals("ats0") && spacesCanBeDisabled) spaces = false;
                answer("OK");
            }
        } else if (isoTpAnswers.containsKey(command)) {
            String[] lines = isoTpAnswers.get(command);
            StringBuilder sb = new StringBuilder();
            for (String line : lines) sb.append(format(line)).append(lineEnd);
            emit(sb.toString() + lineEnd + ">");
        } else {
            answer("?");
        }
    }

    private boolean isUnsupported(String command) {
        for (String prefix : unsupportedPrefixes) if (command.startsWith(prefix)) return true;
        return false;
    }

    private void answer(String text) {
        emit(text + lineEnd + lineEnd + ">");
    }

    private String format(String hex) {
        if (!spaces) return hex;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < hex.length(); i += 2) {
            if (i > 0) sb.append(' ');
            sb.append(hex, i, Math.min(i + 2, hex.length()));
        }
        return sb.toString();
    }

    private void emit(String s) {
        for (char c : s.toCharArray()) output.add(c);
    }
}
