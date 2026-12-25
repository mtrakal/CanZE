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
package lu.fisch.canze.devices

import java.io.IOException
import java.util.Locale
import java.util.concurrent.FutureTask
import java.util.function.Consumer
import java.util.regex.Matcher
import java.util.regex.Pattern
import kotlin.math.max
import kotlin.math.min
import lu.fisch.canze.R
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.classes.trimControlChars
import lu.fisch.canze.data.connection.AppConnectionRestart
import lu.fisch.canze.devices.transport.BluetoothTransport
import lu.fisch.canze.devices.transport.ElmTransport
import lu.fisch.canze.domain.connection.ConnectionRestart
import lu.fisch.canze.domain.elmtest.DongleSpeed
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.AppMessages
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.interfaces.BluetoothEvent

/**
 * Created by robertfisch on 07.09.2015.
 * Main loop fir ELM
 */
class ELM327 @JvmOverloads constructor(
    private val transport: ElmTransport,
    logger: Logger = AppLog,
    messages: UserMessages = AppMessages,
    connectionRestart: ConnectionRestart = AppConnectionRestart,
) : Device(logger, messages, connectionRestart) {
    private var generalTimeout: Int = DEFAULT_TIMEOUT

    private var deviceIsInitialized = false

    private var lastId = 0 // used to skip sending unneeded commands
    private var lastCommandWasFreeFrame = false // ditto

    // capabilities, detected during init. Clones often lack some of these
    private var craSupported = true // ATCRA, else ATCF + ATCM
    private var flowControlSupported = true // ATFCSH / ATFCSD / ATFCSM
    private var cpSupported = true // ATCP (29 bit priority)

    /* ----------------------------------------------------------------
     * Connection
     \ -------------------------------------------------------------- */
    override fun usesBluetoothManager(): Boolean = transport is BluetoothTransport

    // a getter, not an initializer: the transport state changes over time
    override val isConnected: Boolean
        get() = transport.isConnected

    // the connect that is running right now, shared by everyone who asks meanwhile
    private val connectGuard = Any()
    private var pendingConnect: FutureTask<Boolean>? = null

    /**
     * Single flight: screens, the USB permission result and onResume all ask for a connect. A
     * caller that comes while a connect is running waits for its result instead of starting its
     * own attempt afterwards (each attempt to an absent BLE dongle takes the full timeout).
     */
    override fun connect(): Boolean {
        if (usesBluetoothManager()) return isConnected
        if (isConnected) return true
        val task: FutureTask<Boolean>
        val runHere: Boolean
        synchronized(connectGuard) {
            val pending = pendingConnect
            if (pending != null) {
                task = pending
                runHere = false
            } else {
                task = FutureTask { connectOnce() }
                pendingConnect = task
                runHere = true
            }
        }
        if (runHere) {
            try {
                task.run()
            } finally {
                synchronized(connectGuard) { if (pendingConnect === task) pendingConnect = null }
            }
        } else {
            logger.i("ELM327: connect already running, waiting for it")
        }
        return try {
            task.get()
        } catch (e: Exception) {
            false
        }
    }

    // one conversation with the dongle at a time: same lock as init, requests and diagnostics
    @Synchronized
    private fun connectOnce(): Boolean {
        // a replaced device stays down: its dongle may be the new one's (BLE and classic mode of one dongle);
        // e.g. the USB permission result and onResume both connect: init the device only once
        if (released || isConnected) return !released
        directConnectionListener?.onBeforeConnect()
        var connected = transport.connect()
        if (connected && released) {
            // released while connecting: drop the link at once
            transport.disconnect()
            connected = false
        }
        logger.i("ELM327: connect " + transport.name + " > " + connected)
        if (directConnectionListener != null) {
            if (connected) {
                directConnectionListener?.onAfterConnect(null)
            } else {
                directConnectionListener?.onAfterDisconnect()
            }
        }
        return connected
    }

    override fun disconnect() {
        transport.disconnect()
        if (!usesBluetoothManager()) directConnectionListener?.onAfterDisconnect()
    }

    /** Also closes a link of its own (BLE, WiFi, USB; never blocks); classic Bluetooth stays with the Bluetooth manager. */
    override fun release() {
        super.release()
        if (!usesBluetoothManager()) transport.disconnect()
    }

    /* ----------------------------------------------------------------
     * Initialisation
     \ -------------------------------------------------------------- */
    override fun initDevice(toughness: Int, retries: Int): Boolean {
        var retries = retries
        if (initDevice(toughness)) return true
        while (retries-- > 0) {
            logger.d("ELM327: flushWithTimeout")
            flushWithTimeout(500)
            logger.d("ELM327: initDevice(" + toughness + "), " + retries + " retries left")
            if (initDevice(toughness)) return true
        }
        messages.show(UserMessage.Resource(R.string.message_HardResetFailed, MessageLevel.DONGLE))
        logger.w("ELM327: Hard reset failed, restarting connection ...")

        // /----- WE ARE HERE INSIDE THE POLLER THREAD, SO
        // /----- JOINING CAN'T WORK!

        // ... but we don't want the next request to happen,
        // so we need to stop the poller here anyway, but
        // DO NOT JOIN IT!
        cancelPoller()

        (
            Thread(object : Runnable {
                override fun run() {
                    // -- give up and restart the connection, keeping the registered fields
                    logger.i("ELM327: restarting the connection")
                    connectionRestart.restart()
                }
            })
            ).start()

        return false
    }

    @Synchronized
    override fun initDevice(toughness: Int): Boolean {
        logger.i("ELM327: initDevice (" + toughness + ") over " + transport.name)

        var response: String?

        lastInitProblem = ""

        // ensure the dongle header field is set again
        lastId = 0
        lastCommandWasFreeFrame = false

        // extremely soft, just clear the global error condition
        if (toughness == TOUGHNESS_NONE) {
            deviceIsInitialized = true
            return deviceIsInitialized
        }

        if (!transport.isConnected) {
            lastInitProblem = "Not connected (" + transport.name + ")"
            logger.w("ELM327: " + lastInitProblem)
            return false
        }

        deviceIsInitialized = false

        killCurrentOperation()

        // Reset the dongle. Many clones do not implement ATWS (or answer it with garbage), and
        // ATZ takes longer than a single line timeout, so wait for the prompt in both cases.
        if (toughness == TOUGHNESS_HARD) {
            response = sendAndWaitForPrompt("atz", RESET_TIMEOUT)
            if (response.trimControlChars().isEmpty()) response = sendAndWaitForPrompt("atws", RESET_TIMEOUT)
        } else if (toughness == TOUGHNESS_MEDIUM) {
            response = sendAndWaitForPrompt("atws", RESET_TIMEOUT)
            if (response.trimControlChars().isEmpty()) response = sendAndWaitForPrompt("atz", RESET_TIMEOUT)
        } else { // TOUGHNESS_WEAK
            response = sendAndWaitForPrompt("atd", AT_TIMEOUT)
        }
        // some clones answer the reset with an empty line only. ATI must always give a version
        if (!response.uppercase(Locale.getDefault()).contains("ELM") && !VERSION_PATTERN.matcher(response).find()) {
            val ati = sendAndWaitForPrompt("ati", AT_TIMEOUT)
            if (!ati.trimControlChars().isEmpty()) response = ati
        }
        logger.i("ELM327: version: [" + printable(response) + "]")

        response = response.trimControlChars()
        if (response.isEmpty()) {
            lastInitProblem = "ELM is not responding (toughness = " + toughness + ", " + transport.name + ")"
            messages.show(UserMessage.Text(lastInitProblem, MessageLevel.DONGLE))
            return false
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
        for (command in arrayOf<String>("ate0", "ats0", "ath0", "atl0", "atal")) {
            if (sendAt(command) != AT_OK) logger.d("ELM327: optional command " + command + " not supported, continuing")
        }

        if (sendAt("atcaf0") != AT_OK) {
            lastInitProblem = "atcaf0 command problem (dongle does not support raw CAN frames)"
            messages.show(UserMessage.Text(lastInitProblem, MessageLevel.DONGLE))
            return false
        }

        flowControlSupported = sendAt("atfcsh77b") == AT_OK && sendAt("atfcsd300000") == AT_OK && sendAt("atfcsm1") == AT_OK
        if (!flowControlSupported) {
            sendAt("atfcsm0") // back to default flow control, in case only part of it got set
            logger.d("ELM327: custom flow control not supported, using ELM default flow control")
        }

        if (sendAt("atsp6") != AT_OK) {
            lastInitProblem = "atsp6 command problem"
            messages.show(UserMessage.Text(lastInitProblem, MessageLevel.DONGLE))
            return false
        }

        // assume the best, these are re-detected on first use
        craSupported = true
        cpSupported = true

        if (toughness == TOUGHNESS_HARD) {
            toastVersion(response)
        }

        deviceIsInitialized = true
        return deviceIsInitialized
    }

    private fun toastVersion(response: String) {
        val upper = response.uppercase(Locale.getDefault())
        val matcher: Matcher = VERSION_PATTERN.matcher(response)
        val elmVersion = if (matcher.find()) matcher.group(1).toInt() * 10 + matcher.group(2).toInt() else 0
        logger.i("ELM327: version " + elmVersion + ", flow control " + flowControlSupported)

        if (upper.contains("INNOCAR")) {
            messages.show(UserMessage.Resource(R.string.message_ELM8015Ready, MessageLevel.DONGLE))
        } else if (elmVersion == 13) {
            messages.show(UserMessage.Resource(R.string.message_ELM13Ready, MessageLevel.DONGLE))
        } else if (elmVersion == 14) {
            messages.show(UserMessage.Resource(R.string.message_ELM14Ready, MessageLevel.DONGLE))
        } else if (elmVersion == 15 && flowControlSupported) {
            messages.show(UserMessage.Resource(R.string.message_ELMReady, MessageLevel.DONGLE))
        } else if (flowControlSupported) {
            // a v2.x or unknown version that passed initialisation: most likely a clone, but it
            // does the job. Do not set lastInitProblem, as it did work
            messages.show(
                UserMessage.Text(
                    AppStrings.getStringSingle(R.string.message_ELMReady) + " [" + response.replace("\r", " ").trimControlChars() + "]",
                    MessageLevel.DONGLE,
                ),
            )
        } else {
            lastInitProblem = AppStrings.getStringSingle(R.string.message_ELMUnknown)
            messages.show(UserMessage.Text(lastInitProblem + " (no custom flow control)", MessageLevel.DONGLE))
        }
    }

    /* ----------------------------------------------------------------
     * Low level communication
     \ -------------------------------------------------------------- */
    private fun killCurrentOperation() {
        // ensure any running operation is stopped
        // sending a return might restart the last command. Bad plan.
        sendNoWait("x")
        // discard everything that still comes in
        flushWithTimeoutCore(200, '\u0000')
        // if a command was running, it is interrupted now and the ELM is waiting for a command.
        // However, if there was no command running, the x in the buffer will screw up the next
        // command. There are two possibilities: Sending a Backspace and hope for the best, or
        // sending x <CR> and being sure the ELM will report an unknown command (prompt a ? mark),
        // as it will be processing either x <CR> or xx <CR>. We choose the latter and discard
        // the ? anser
        sendNoWait("x\r")
        if (!flushWithTimeoutCore(500, '\u0000')) {
            logger.w("ELM327: KillCurrentOperation unable to flush after x")
        }
    }

    private fun flushWithTimeout(timeout: Int, eom: Char = '\u0000') {
        if (flushWithTimeoutCore(timeout, eom)) return
        killCurrentOperation()
    }

    private fun flushWithTimeoutCore(timeout: Int, eom: Char): Boolean {
        // empty incoming buffer
        // just make sure there is no previous response
        // the ELM might be in a mode where it is spewing out data, and that might put this
        // method in an endless loop. If there are more than 100 character flushed, return false
        // this should normally be followed by a failure and thus device re-initialisation

        var count = 100

        try {
            // fast track, don't use expensive calendar.....
            if (timeout == 0) {
                while (transport.isConnected && transport.available() > 0) {
                    transport.read()
                    if (count-- == 0) return false
                }
            } else {
                var end = System.currentTimeMillis() + timeout
                while (System.currentTimeMillis() < end) {
                    // read a byte
                    if (!transport.isConnected) return false
                    if (transport.available() > 0) {
                        // absorb the characters
                        while (transport.available() > 0) {
                            val c = transport.read()
                            if (c == eom.code) return true
                            if (count-- == 0) return false
                        }
                        // restart the timer
                        end = System.currentTimeMillis() + timeout
                    } else {
                        // let the system breath if there was no data
                        Thread.sleep(5)
                    }
                }
            }
        } catch (e: IOException) {
            // ignore
        } catch (e: InterruptedException) {
        }
        return true
    }

    /**
     * Send an AT command and classify the answer.
     */
    private fun sendAt(command: String?): Int {
        var response = ""
        for (i in 2 downTo 1) {
            response = sendAndWaitForPrompt(command, AT_TIMEOUT).uppercase(Locale.getDefault())
            if (response.contains("OK")) return AT_OK
            // unknown command. Retry once, the ? might have been caused by garbage in the buffer
            if (response.contains("?") && i == 1) {
                logger.d("ELM327: [" + command + "] not supported by dongle")
                return AT_UNSUPPORTED
            }
        }
        logger.d("ELM327.sendAt c:" + command + " res:" + printable(response))
        return if (response.contains("?")) AT_UNSUPPORTED else AT_NO_ANSWER
    }

    private fun initCommandExpectOk(command: String?): Boolean {
        if (sendAt(command) == AT_OK) return true
        messages.show(UserMessage.Text("Error [" + command + "]", MessageLevel.DONGLE))
        return false
    }

    private fun sendNoWait(command: String?) {
        if (!transport.isConnected) return
        if (command != null) {
            transport.write(command)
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
    private fun sendAndWaitForPrompt(command: String?, timeout: Int): String {
        if (!transport.isConnected) return ""

        flushWithTimeout(10, '>')
        transport.write(command + "\r")
        logger.d("Send > " + command)

        val readBuffer = StringBuilder()
        var end = System.currentTimeMillis() + timeout
        var finalAnswerSeen = false
        try {
            while (System.currentTimeMillis() < end) {
                if (transport.available() > 0) {
                    val data = transport.read()
                    if (data == -1) continue
                    var ch = data.toChar()
                    if (ch == '>') {
                        // the ELM always answers something before its prompt, so a prompt
                        // without anything before it is a stale one from the previous command
                        if (readBuffer.toString().trimControlChars().isEmpty()) continue
                        logger.d("Recv < " + printable(readBuffer.toString()))
                        return readBuffer.toString()
                    }
                    if (ch == '\n') ch = '\r'
                    if (ch.code == 0) continue // some clones send NUL bytes

                    readBuffer.append(ch)
                    if (readBuffer.length > 1000) break // babbling, give up

                    if (!finalAnswerSeen && (ch == '\r' || ch == '?')) {
                        val upper = readBuffer.toString().uppercase(Locale.getDefault())
                        if (upper.contains("OK") || upper.contains("?")) {
                            finalAnswerSeen = true
                            end = min(end, System.currentTimeMillis() + 200)
                        }
                    }
                } else {
                    Thread.sleep(5)
                }
            }
        } catch (e: IOException) {
            // ignore
        } catch (e: InterruptedException) {
        }
        logger.w("ELM327: no prompt for [" + command + "] [" + printable(readBuffer.toString()) + "]")
        return readBuffer.toString()
    }

    /**
     * Send a command (or nothing if command is null) and read answerLinesCount non empty lines.
     * Empty lines, echoed commands and stale prompts are skipped, spaces are removed. A prompt
     * after data means the ELM is done, so we stop even if we got less lines than expected.
     *
     * @return the lines, each terminated by \r. Empty on timeout.
     */
    private fun sendAndWaitForAnswer(command: String?, answerLinesCount: Int): String {
        var maxLengthCounter = 8192 // char = nibble. ISO-TP can be up to 4095 bytes

        if (!transport.isConnected) return ""

        if (command != null) {
            flushWithTimeout(10, '>')
            // send the command
            transport.write(command + "\r")
        }

        logger.d("Send > " + command)

        var linesToGo = max(1, answerLinesCount)
        val readBuffer = StringBuilder()
        val line = StringBuilder()
        // wait for answer
        // slow links (BLE) need more time before the first byte arrives
        var end = System.currentTimeMillis() + generalTimeout + transport.extraLatency()
        var timedOut = false
        var stop = false
        try {
            while (!stop && !timedOut) {
                if (transport.isConnected && transport.available() > 0) {
                    val data = transport.read()
                    if (data != -1) {
                        var ch = data.toChar()
                        if (ch == '\n') ch = '\r'
                        if (ch == EOM1 || ch == EOM2 || ch == EOM3) {
                            if (ch == EOM3) line.append(ch)
                            val content = line.toString().replace(" ", "").trimControlChars()
                            line.setLength(0)
                            if (!content.isEmpty() && !isEcho(content, command)) {
                                readBuffer.append(content).append(EOM1)
                                if (--linesToGo <= 0) {
                                    stop = true
                                } else {
                                    end = System.currentTimeMillis() + generalTimeout // restart the timeout
                                }
                            }
                            // a prompt with data in means the ELM is done. A prompt without data is
                            // a stale one from the previous command (slow dongle), ignore it
                            if (ch == EOM2 && readBuffer.length > 0) stop = true
                        } else if (ch.code != 0) {
                            line.append(ch)
                            if (--maxLengthCounter <= 0) timedOut = true // well, this is a timed"In", as in, too many characters
                        }
                    }
                } else {
                    // let the system breath if there was no data
                    Thread.sleep(5)
                }

                if (System.currentTimeMillis() > end) {
                    timedOut = true
                }
            }
        } catch (e: IOException) {
            // ignore
        } catch (e: InterruptedException) {
        }

        // set the flag that a timeout has occurred. someThingWrong can be inspected anywhere, but we reset the device after a full filter has been run
        if (timedOut) {
            messages.show(UserMessage.Text("Timeout on [" + command + "] [" + printable(readBuffer.toString() + line.toString()) + "]", MessageLevel.DONGLE))
            logger.w("ELM327: sendAndWaitForAnswer > timed out on [" + command + "] [" + printable(readBuffer.toString() + line.toString()) + "]")
            return ("")
        }

        logger.d("Recv < " + readBuffer)
        return readBuffer.toString()
    }

    /**
     * Raw dongle diagnostics for the ELM test screen: does the dongle see traffic on the bus, and
     * does the EVC answer the CanZE way (raw ISO-TP frames, ATCAF0) and the standard way (ATCAF1,
     * the dongle builds the frames, as most other apps do)? All answers are reported as they are.
     * The poller must be stopped. The dongle is initialised again at the end.
     */
    @Synchronized
    fun runDiagnostics(report: Consumer<String?>) {
        diag(report, "atz", RESET_TIMEOUT)
        for (command in arrayOf<String>("ate0", "atl0", "ats1", "ath1", "ati", "atrv", "atsp6", "atdp", "atcs")) diag(report, command, AT_TIMEOUT)

        report.accept("--- bus traffic (atma " + DIAG_MONITOR_TIME + " ms)\n")
        flushWithTimeout(10, '>')
        sendNoWait("atma\r")
        var traffic = readUntilPrompt(DIAG_MONITOR_TIME, 1500)
        // any character stops the monitor
        sendNoWait("x")
        traffic += readUntilPrompt(AT_TIMEOUT, 1000)
        report.accept("atma: " + printable(traffic) + "\n")
        diag(report, "atcs", AT_TIMEOUT)

        report.accept("--- EVC, CanZE way (atcaf0, custom flow control)\n")
        for (command in arrayOf<String>("atcaf0", "atsh7e4", "atcra7ec", "atfcsh7e4", "atfcsd300000", "atfcsm1")) diag(report, command, AT_TIMEOUT)
        diagRequest(report, "03222003")

        report.accept("--- EVC, standard way (atcaf1)\n")
        diag(report, "atfcsm0", AT_TIMEOUT)
        diag(report, "atcaf1", AT_TIMEOUT)
        diagRequest(report, "222003")

        report.accept("--- standard way, no receive filter (any ECU)\n")
        diag(report, "atar", AT_TIMEOUT)
        diagRequest(report, "222003")
        diag(report, "atcs", AT_TIMEOUT)

        report.accept("--- init again: " + initDevice(TOUGHNESS_HARD) + "\n")
    }

    /**
     * The two speed tests of [ElmSpeedTest] (small requests, then the whole bus) for the ELM test
     * screen. The poller must be stopped. The dongle is initialised again at the end.
     */
    @Synchronized
    fun measureSpeed(report: (String) -> Unit): DongleSpeed {
        val speed = ElmSpeedTest(transport).run(report)
        report("init again: " + initDevice(TOUGHNESS_HARD) + "\n")
        return speed
    }

    private fun diag(report: Consumer<String?>, command: String?, timeout: Int) {
        report.accept(command + ": " + printable(sendAndWaitForPrompt(command, timeout).trimControlChars()) + "\n")
    }

    private fun diagRequest(report: Consumer<String?>, command: String?) {
        var answer = sendAndWaitForPrompt(command, DIAG_REQUEST_TIMEOUT)
        if (answer.trimControlChars().isEmpty()) {
            // a clone may wait for the bus forever: stop it so the next command is understood
            sendNoWait("x")
            answer = "(no answer in " + DIAG_REQUEST_TIMEOUT + " ms) " + readUntilPrompt(AT_TIMEOUT, 1000)
        }
        report.accept(command + ": " + printable(answer.trimControlChars()) + "\n")
    }

    /**
     * The bus recorder: listens to the 11 bit CAN ids of each of [ranges] (ATCF filter and ATCM
     * mask, with the ids in the answer: ATH1) for [dwellMs] in turn, round and round, until
     * [running] turns false. Each frame goes to [onFrame] as hex, the 3 digit id first. Returns
     * the last thing the dongle said that is not a frame (BUFFER FULL, CAN ERROR), else null.
     * Sends nothing on the bus. The poller must be stopped; the dongle is initialised again at the end.
     */
    @Synchronized
    fun monitorBus(ranges: List<Pair<String, String>>, dwellMs: Long, running: () -> Boolean, onFrame: (String) -> Unit): String? {
        var problem: String? = null
        if (sendAt("ath1") != AT_OK) problem = "ath1 not accepted"
        while (problem == null && running()) {
            for ((filter, mask) in ranges.asSequence().takeWhile { running() }) {
                val filtered = sendAt("atcf" + filter) == AT_OK && sendAt("atcm" + mask) == AT_OK
                problem = if (filtered) monitorFor(dwellMs, running, onFrame) ?: problem else "atcf/atcm not accepted"
                if (!filtered) break
            }
        }
        initDevice(TOUGHNESS_MEDIUM)
        return problem
    }

    /** One ATMA for [dwellMs] (or until [running] turns false); the frames to [onFrame], the last other line returned. */
    private fun monitorFor(dwellMs: Long, running: () -> Boolean, onFrame: (String) -> Unit): String? {
        val lines = MonitorLines(onFrame)
        val end = System.currentTimeMillis() + dwellMs
        flushWithTimeout(10, '>')
        sendNoWait("atma\r")
        // true once the dongle stopped by itself (buffer full: it shows the prompt)
        var stopped = false
        try {
            while (!stopped && System.currentTimeMillis() < end && running()) stopped = readMonitorChar(lines)
        } catch (e: IOException) {
            lines.said = "io: " + e.message
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        if (!stopped) {
            // any character stops the monitor
            sendNoWait("x")
            flushWithTimeout(MONITOR_STOP_TIMEOUT, '>')
        }
        return lines.said
    }

    /** One character of a running ATMA to [lines]; true at the prompt. */
    private fun readMonitorChar(lines: MonitorLines): Boolean {
        if (transport.available() <= 0) {
            Thread.sleep(2)
            return false
        }
        val data = transport.read()
        return data != -1 && lines.add(data.toChar())
    }

    /** The lines of a running ATMA: frames (hex) to [onFrame], the last other line in [said]. */
    private class MonitorLines(private val onFrame: (String) -> Unit) {
        var said: String? = null
        private val line = StringBuilder()

        /** Adds [ch]; true at the prompt (the dongle stopped). */
        fun add(ch: Char): Boolean {
            if (ch != '\r' && ch != '\n' && ch != '>') {
                if (ch.code != 0) line.append(ch)
                return false
            }
            val text = line.toString().replace(" ", "").trimControlChars()
            line.setLength(0)
            if (text.isNotEmpty() && !isEcho(text, "atma")) if (isHex(text)) onFrame(text) else said = text
            return ch == '>'
        }
    }

    /**
     * Read whatever comes in until the prompt, the timeout or maxLength characters.
     */
    private fun readUntilPrompt(timeout: Int, maxLength: Int): String {
        val readBuffer = StringBuilder()
        val end = System.currentTimeMillis() + timeout
        try {
            while (System.currentTimeMillis() < end && readBuffer.length < maxLength) {
                if (transport.available() > 0) {
                    val data = transport.read()
                    if (data == -1) continue
                    var ch = data.toChar()
                    if (ch == '>') break
                    if (ch == '\n') ch = '\r'
                    if (ch.code != 0) readBuffer.append(ch)
                } else {
                    Thread.sleep(5)
                }
            }
        } catch (e: IOException) {
            // ignore
        } catch (e: InterruptedException) {
        }
        return readBuffer.toString()
    }

    /**
     * Only accept frames from the given id. ATCRA if supported, else the older filter/mask pair.
     */
    private fun setReceiveFilter(idHex: String): Boolean {
        if (craSupported) {
            val result = sendAt("atcra" + idHex)
            if (result == AT_OK) return true
            if (result != AT_UNSUPPORTED) return false
            logger.d("ELM327: ATCRA not supported, falling back to ATCF/ATCM")
            craSupported = false
        }
        val mask = if (idHex.length > 3) "1fffffff" else "7ff"
        return sendAt("atcf" + idHex) == AT_OK && sendAt("atcm" + mask) == AT_OK
    }

    @Synchronized
    override fun requestFreeFrame(frame: Frame): Message {
        if (!deviceIsInitialized) {
            return Message(frame, "-E-Re-initialisation needed", true)
        }

        var hexData: String?

        // ensure the ATCRA filter is reset in the next NON free frame request
        lastCommandWasFreeFrame = true

        // EML needs the filter to be 3 hex symbols and contains the from CAN id of the ECU.
        // getFromIdHex returns 3 chars for 11 bit id, and 8 bits for a 29 bit id
        val emlFilter = frame.fromIdHex

        logger.d("ELM327: requestFreeFrame: filter " + emlFilter)
        if (!setReceiveFilter(emlFilter)) return Message(frame, "-E-Problem sending atcra command", true)

        // atma     (wait for one answer line)
        generalTimeout = (frame.interval * intervalMultiplicator + 50).toInt()
        if (generalTimeout < MINIMUM_TIMEOUT) generalTimeout = MINIMUM_TIMEOUT
        logger.d("ELM327: requestFreeFrame > TIMEOUT = " + generalTimeout)

        // wait for the first line
        hexData = sendAndWaitForAnswer("atma", 1)

        logger.d("ELM327: requestFreeFrame > hexData = [" + hexData + "]")
        // the dongle starts babbling now. sendAndWaitForAnswer should stop at the first full line
        // ensure any running operation is stopped
        // sending a return might restart the last command. Bad plan.
        sendNoWait("x")
        // let it settle down, the ELM should indicate STOPPED then prompt >
        flushWithTimeout(100, '>')
        generalTimeout = DEFAULT_TIMEOUT

        // atar     (clear filter)
        // AM has suggested the atar might not be neccesary as it might only influence cra filters and they are always set
        // however, make sure proper flushing is done
        // if cra does influence ISO-TP requests, an small optimization might be to only sending an atar when switching from free
        // frames to isotp frames.
        // if (!initCommandExpectOk("atar")) someThingWrong |= true;
        hexData = hexData.trimControlChars()
        if (hexData.isEmpty()) {
            return Message(frame, "-E-data empty", true)
        } else if (!isHex(hexData)) {
            return Message(frame, "-E-unexpected answer:" + hexData, true)
        } else {
            return Message(frame, hexData, false)
        }
    }

    @Synchronized
    override fun requestIsoTpFrame(frame: Frame): Message {
        if (!deviceIsInitialized) {
            return Message(frame, "-E-Re-initialisation needed", true)
        }

        var hexData: String?
        var len: Int

        // PERFORMANCE ENHANCEMENT: only send ATAR if coming from a free frame
        if (lastCommandWasFreeFrame) {
            if (craSupported) {
                // atar     (clear filter set by free frame capture method)
                if (!initCommandExpectOk("atar")) {
                    return Message(frame, "-E-Problem sending atar command", true)
                }
            } else {
                // the ATCF/ATCM filter is not cleared by ATAR, so force setting the ECU filter again
                lastId = 0
            }
            lastCommandWasFreeFrame = false
        }

        // PERFORMANCE ENHANCEMENT II: lastId contains the CAN id of the previous ISO-TP command. If
        // the current ID is the same, no need to re-address that ECU. Even if different ECU but
        // same id length, no change 11/29 bit mode needed either.
        // (re)enabled after 1.54 release
        // lastId = 0;
        if (lastId != frame.fromId) {
            // IIa: 11/29 bit mode change only if needed
            if (frame.isExtended) {
                if (lastId < 0x1000) {
                    // switch to 29 bit
                    if (!initCommandExpectOk("atsp7")) return Message(frame, "-E-Problem sending atsp7 command", true)
                    // set prio using AT CP
                    if (cpSupported) {
                        val result = sendAt("atcp" + frame.toIdHexMSB)
                        if (result == AT_UNSUPPORTED) {
                            cpSupported = false
                        } else if (result != AT_OK) {
                            return Message(frame, "-E-Problem sending atcp command", true)
                        }
                    }
                }
            } else {
                if (lastId >= 0x1000 || lastId == 0) { // 0 check if optimization II is disabled
                    // switch to 11 bit
                    if (!initCommandExpectOk("atsp6")) return Message(frame, "-E-Problem sending atsp6 command", true)
                }
            }

            // change ECU address
            // Set header
            if (!initCommandExpectOk("atsh" + frame.toIdHexLSB)) return Message(frame, "-E-Problem sending atsh command", true)
            // Set filter
            if (!setReceiveFilter(frame.fromIdHex)) return Message(frame, "-E-Problem sending atcra command", true)
            // Set flow control response ID
            if (flowControlSupported && !initCommandExpectOk("atfcsh" + frame.toIdHex)) return Message(frame, "-E-Problem sending atfcsh command", true)

            lastId = frame.fromId
        }

        // ISOTP outgoing starts here
        val outgoingLength = frame.requestId.length
        var elmResponse = ""
        if (outgoingLength <= 14) {
            // SINGLE transfers up to 7 bytes. If we ever implement extended addressing (which is
            // not the same as 29 bits mode) this driver considers this simply data
            // 022104           ISO-TP single frame - length 2 - payload 2104, which means PID 21 (??), id 04 (see first tab).
            val elmCommand = "0" + (outgoingLength / 2) + frame.requestId
            // send SING frame.
            elmResponse = sendAndWaitForAnswer(elmCommand, 1).replace("\r", "")
        } else {
            var startIndex = 0
            var endIndex = 12
            // send FRST frame.
            var elmCommand = String.format("1%03X", outgoingLength / 2) + frame.requestId.substring(startIndex, endIndex)
            var elmFlowResponse = sendAndWaitForAnswer(elmCommand, 1).replace("\r", "")
            startIndex = endIndex
            if (startIndex > outgoingLength) startIndex = outgoingLength
            endIndex += 14
            if (endIndex > outgoingLength) endIndex = outgoingLength
            var next = 1
            while (startIndex < outgoingLength) {
                // prepare NEXT frame.
                elmCommand = String.format("2%01X", next) + frame.requestId.substring(startIndex, endIndex)
                // for the moment we ignore block size, just 1 or all. Also ignore delay
                if (elmFlowResponse.startsWith("3000")) {
                    // The receiving ECU expects all data to be sent without further flow control,
                    // the ELM still answers with at least a \n after each sent frame.
                    // Since there are no further flow control frames, we just pretent the answer
                    // of each frame is the actual answer and won't change the FlowResponse
                    elmResponse = sendAndWaitForAnswer(elmCommand, 1).replace("\r", "")
                } else if (elmFlowResponse.startsWith("30")) {
                    // The receiving ECU expects the next frame of data to be sent, and it will
                    // respond with the next flow control command, or the actual answer. We just
                    // pretent the answer of the frame is both the actual answer as wel as the next
                    // FlowResponse
                    elmFlowResponse = sendAndWaitForAnswer(elmCommand, 1).replace("\r", "")
                    elmResponse = elmFlowResponse
                } else {
                    return Message(frame, "-E-ISOTP tx flow Error:" + elmFlowResponse, true)
                }
                startIndex = endIndex
                if (startIndex > outgoingLength) startIndex = outgoingLength
                endIndex += 14
                if (endIndex > outgoingLength) endIndex = outgoingLength
                if (next == 15) {
                    next = 0
                } else {
                    next++
                }
            }
        }

        // ISOTP receiver starts here
        // clean-up if there is mess around
        elmResponse = elmResponse.trimControlChars()
        if (elmResponse.startsWith(">")) elmResponse = elmResponse.substring(1)

        // quit on error conditions (spaces are already removed by sendAndWaitForAnswer)
        if (elmResponse.isEmpty()) {
            return Message(frame, "-E-Empty result", true)
        } else if (elmResponse.equals("CANERROR", ignoreCase = true)) {
            return Message(frame, "-E-Can Error", true)
        } else if (elmResponse == "?") {
            return Message(frame, "-E-Unknown command", true)
        } else if (!isHex(elmResponse)) {
            // NO DATA, BUFFER FULL, STOPPED, <RX ERROR, ...
            flushWithTimeout(400, '>')
            return Message(frame, "-E-ISOTP rx error:" + elmResponse, true)
        }

        // get type (first nibble of first line)
        when (elmResponse.substring(0, 1)) {
            "0" -> try {
                len = elmResponse.substring(1, 2).toInt(16)
                // remove 2 nibbles (type + length)
                hexData = elmResponse.substring(2)
                // and we're done
            } catch (e: StringIndexOutOfBoundsException) {
                return Message(frame, "-E-ISOTP rx unexpected length of SING frame:" + elmResponse, true)
            } catch (e: NumberFormatException) {
                return Message(frame, "-E-ISOTP rx uninterpretable length of SING frame:" + elmResponse, true)
            }

            "1" -> {
                try {
                    len = elmResponse.substring(1, 4).toInt(16)
                    // remove 4 nibbles (type + length)
                    hexData = elmResponse.substring(4)
                } catch (e: StringIndexOutOfBoundsException) {
                    return Message(frame, "-E-ISOTP rx unexpected length of FRST frame:" + elmResponse, true)
                } catch (e: NumberFormatException) {
                    return Message(frame, "-E-ISOTP rx uninterpretable length of FRST frame:" + elmResponse, true)
                }
                // calculate the # of frames to come. 6 byte are in and each of the 0x2 frames has a payload of 7 bytes
                val framesToReceive = len / 7 // read this as ((len - 6 [remaining characters]) + 6 [offset to / 7, so 0->0, 1-7->7, etc]) / 7
                // get all remaining 0x2 (NEXT) frames
                val lines0x1 = sendAndWaitForAnswer(null, framesToReceive)
                // split into lines with hex data
                val hexDataLines = lines0x1.split("[\\r]+".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
                var next = 1
                for (hexDataLine in hexDataLines) {
                    // ignore empty lines
                    var hexDataLine = hexDataLine
                    hexDataLine = hexDataLine.trimControlChars()
                    if (hexDataLine.length > 2) {
                        // check the proper sequence
                        if (hexDataLine.startsWith(String.format("2%01X", next))) {
                            // cut off the first byte (type + sequence) and add to the result
                            hexData += hexDataLine.substring(2)
                        } else {
                            return Message(frame, "-E-ISOTP rx out of sequence:" + hexDataLine, true)
                        }
                        if (next == 15) {
                            next = 0
                        } else {
                            next++
                        }
                    }
                }
            }

            else -> {
                flushWithTimeout(400, '>')
                return Message(frame, "-E-ISOTP rx unexpected 1st nibble of 1st frame:" + elmResponse, true)
            }
        }

        // There was spurious error here, that immediately sending another command STOPPED the still not entirely finished ISO-TP command.
        // It was probably still sending "OK>" or just ">". So, the next command files and if it was i.e. an atcra f a free frame capture,
        // the following ATMA immediately overwhelmed the ELM as no filter was set.
        // As a solution, added this wait for a > after an ISO-TP command.
        flushWithTimeout(400, '>')
        len *= 2

        // Having less data than specified in length is actually an error, but at least we do not need so substr it
        // if there is more data than specified in length, that is OK (filler bytes in the last frame), so cut those away
        hexData =
            if (hexData.length <=
                len
            ) {
                hexData.trimControlChars().lowercase(Locale.getDefault())
            } else {
                hexData.substring(0, len).trimControlChars().lowercase(Locale.getDefault())
            }

        if (hexData.isEmpty()) {
            return Message(frame, "-E-ISOTP rx data empty", true)
        } else if (!answersRequest(frame.responseId, hexData)) {
            // a late answer to an earlier request (seen: 223204 answered to a 222003 speed request,
            // decoded as 327 km/h). Decoding it would show the value of another field.
            return Message(frame, "-E-ISOTP rx answer to another request:" + hexData, true)
        } else {
            return Message(frame, hexData.lowercase(Locale.getDefault()), false)
        }
    }

    companion object {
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
        private const val DEFAULT_TIMEOUT = 500
        private const val MINIMUM_TIMEOUT = 100

        // AT commands are answered with OK<cr>> by real ELMs, but some clones are slow
        private const val AT_TIMEOUT = 1000

        // ATZ takes about 1s on real ELMs, some clones need more
        private const val RESET_TIMEOUT = 3000

        // define End Of Message for this type of reader
        private const val EOM1 = '\r'
        private const val EOM2 = '>'
        private const val EOM3 = '?'

        private const val AT_OK = 0
        private const val MONITOR_STOP_TIMEOUT = 500
        private const val AT_UNSUPPORTED = 1
        private const val AT_NO_ANSWER = 2

        private val VERSION_PATTERN: Pattern = Pattern.compile("[Vv]\\s?(\\d)\\.(\\d)")

        // listener for transports that are not managed by the BluetoothManager (USB, WiFi)
        private var directConnectionListener: BluetoothEvent? = null

        @JvmStatic
        fun setDirectConnectionListener(listener: BluetoothEvent?) {
            directConnectionListener = listener
        }

        private fun isEcho(content: String, command: String?): Boolean = command != null && content.equals(command.replace(" ", ""), ignoreCase = true)

        private fun printable(s: String): String = s.replace("\r", "<cr>").replace(" ", "<sp>")

        /* ----------------------------------------------------------------
         * Diagnostics
     \ -------------------------------------------------------------- */
        private const val DIAG_REQUEST_TIMEOUT = 3000
        private const val DIAG_MONITOR_TIME = 2000

        private fun isHex(s: String): Boolean {
            for (i in 0..<s.length) {
                if (s.get(i).digitToIntOrNull(16) ?: -1 < 0) return false
            }
            return true
        }

        /**
         * Whether [data] answers the request whose positive response starts with [responseId]. A
         * negative response (`7f`) answers any request. Services 22 and 21 must echo their full
         * identifier (`62xxxx`, `61xx`); for other services (e.g. `5902af`, where `af` is the
         * availability mask of the ECU, not of the request) only the service byte is compared.
         */
        internal fun answersRequest(responseId: String?, data: String): Boolean {
            val id = responseId?.trimControlChars()?.lowercase(Locale.ROOT).orEmpty()
            val answer = data.lowercase(Locale.ROOT)
            if (id.isEmpty() || answer.startsWith(NEGATIVE_RESPONSE)) return true
            val significant = when {
                id.startsWith(READ_DATA_BY_IDENTIFIER) -> READ_DATA_BY_IDENTIFIER_LENGTH
                id.startsWith(READ_DATA_BY_LOCAL_ID) -> READ_DATA_BY_LOCAL_ID_LENGTH
                else -> SERVICE_LENGTH
            }
            return answer.startsWith(id.take(significant))
        }

        private const val NEGATIVE_RESPONSE = "7f"
        private const val READ_DATA_BY_IDENTIFIER = "62"
        private const val READ_DATA_BY_IDENTIFIER_LENGTH = 6
        private const val READ_DATA_BY_LOCAL_ID = "61"
        private const val READ_DATA_BY_LOCAL_ID_LENGTH = 4
        private const val SERVICE_LENGTH = 2
    }
}
