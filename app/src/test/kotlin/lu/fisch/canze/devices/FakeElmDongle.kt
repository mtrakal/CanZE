package lu.fisch.canze.devices

import java.util.ArrayDeque
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import lu.fisch.canze.devices.transport.ElmTransport

/**
 * Simulated ELM327 dongle. Can behave like a genuine ELM327 or like a cheap clone: echo that
 * cannot be switched off, spaces, CR LF line ends and "?" for commands it does not know.
 */
internal class FakeElmDongle : ElmTransport {
    val receivedCommands: MutableList<String> = ArrayList()
    val unsupportedPrefixes: MutableSet<String> = HashSet()
    val isoTpAnswers: MutableMap<String, Array<String>> = HashMap()
    var version = "ELM327 v1.5"
    var freeFrameLine = "123456789ABCDEF0"
    var lineEnd = "\r"
    var echo = true
    var echoCanBeDisabled = true
    var spaces = true
    var spacesCanBeDisabled = true

    /** How many frames an atma sends, and what it says after them (then it stops by itself), e.g. BUFFER FULL. */
    var monitorLines = MONITOR_LINES
    var monitorEnd: String? = null

    private val output = ArrayDeque<Char>()
    private val input = StringBuilder()
    private var monitoring = false

    var connected = true

    /** like a BLE dongle out of range: connect fails after waiting */
    @Volatile
    var connectSucceeds = true

    @Volatile
    var connectDelayMs = 0L
    val connectCalls = AtomicInteger()

    override fun connect(): Boolean {
        connectCalls.incrementAndGet()
        if (connectDelayMs > 0) {
            try {
                Thread.sleep(connectDelayMs)
            } catch (_: InterruptedException) {
                return false
            }
        }
        connected = connectSucceeds
        return connectSucceeds
    }

    override fun disconnect() {
        connected = false
    }

    override val isConnected: Boolean
        get() = connected

    @Synchronized
    override fun available(): Int = output.size

    @Synchronized
    override fun read(): Int = output.poll()?.code ?: -1

    @Synchronized
    override fun write(message: String) {
        for (c in message) {
            if (monitoring) {
                // any character stops a monitor command
                monitoring = false
                emit(lineEnd + "STOPPED" + lineEnd + lineEnd + ">")
                continue
            }
            if (c == '\r') {
                handle(input.toString().trim().lowercase(Locale.ROOT))
                input.setLength(0)
            } else {
                input.append(c)
            }
        }
    }

    override val name: String
        get() = "fake"

    private fun handle(command: String) {
        receivedCommands.add(command)
        if (echo) emit(command + lineEnd)

        val answer = isoTpAnswers[command]
        when {
            command.startsWith("at") -> handleAt(command)
            answer != null -> emit(answer.joinToString("") { format(it) + lineEnd } + lineEnd + ">")
            else -> answer("?")
        }
    }

    private fun handleAt(command: String) {
        when {
            isUnsupported(command) -> answer("?")

            command == "atz" || command == "atws" -> {
                echo = true
                spaces = true
                emit(lineEnd + lineEnd)
                answer(version)
            }

            command == "ati" -> answer(version)

            command == "atma" -> {
                monitoring = true
                repeat(monitorLines) { emit(format(freeFrameLine) + lineEnd) }
                monitorEnd?.let {
                    monitoring = false
                    emit(it + lineEnd + lineEnd + ">")
                }
            }

            else -> {
                if (command == "ate0" && echoCanBeDisabled) echo = false
                if (command == "ats0" && spacesCanBeDisabled) spaces = false
                answer("OK")
            }
        }
    }

    private fun isUnsupported(command: String): Boolean = unsupportedPrefixes.any { command.startsWith(it) }

    private fun answer(text: String) {
        emit(text + lineEnd + lineEnd + ">")
    }

    private fun format(hex: String): String = if (spaces) hex.chunked(2).joinToString(" ") else hex

    private fun emit(s: String) {
        s.forEach { output.add(it) }
    }

    companion object {
        private const val MONITOR_LINES = 3

        fun genuine(): FakeElmDongle = FakeElmDongle()

        fun cheapClone(): FakeElmDongle = FakeElmDongle().apply {
            version = "ELM327 v2.1"
            lineEnd = "\r\n"
            echoCanBeDisabled = false
            spacesCanBeDisabled = false
            unsupportedPrefixes += listOf("ats0", "atl0", "atal", "atfc", "atcra", "atcp")
        }
    }
}
