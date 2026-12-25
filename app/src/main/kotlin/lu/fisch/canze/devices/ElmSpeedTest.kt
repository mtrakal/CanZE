package lu.fisch.canze.devices

import java.io.IOException
import java.util.Locale
import lu.fisch.canze.devices.transport.ElmTransport

/**
 * Two speed tests of an ELM327 link, for the ELM test screen:
 *
 * - **small**: [requests] short commands (`ati`) one after the other. Each waits for its answer, so this is
 *   the round trip of the link (what the poller sees), not its throughput. Works without a car.
 * - **large**: the whole bus (`atma`, no filter) for [monitorMs], read as fast as possible, once without and
 *   once with spaces in the frames. Frames per second and bytes per second show what the dongle delivers; a
 *   `BUFFER FULL` shows that it cannot keep up, and how many bytes came before it. With spaces each frame is
 *   about a third longer: fewer frames per second then means the link (UART, Bluetooth) is the limit, the
 *   same number means the dongle firmware is. Needs bus traffic (a car with the ignition on).
 *
 * Talks to [transport] directly; the dongle must be initialised (echo off) and the poller stopped.
 * The caller initialises the dongle again afterwards.
 */
class ElmSpeedTest(
    private val transport: ElmTransport,
    private val requests: Int = REQUESTS,
    private val monitorMs: Long = MONITOR_MS,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    fun run(report: (String) -> Unit) {
        report(small() + "\n")
        val withoutSpaces = large(spaces = false)
        report(withoutSpaces.text + "\n")
        val withSpaces = large(spaces = true)
        report(withSpaces.text + "\n")
        verdict(withoutSpaces, withSpaces)?.let { report(it + "\n") }
    }

    private fun small(): String {
        drain()
        var bytes = 0
        var answered = 0
        val start = clock()
        repeat(requests) {
            val answer = command("ati")
            bytes += answer.length + "ati\r".length
            if (answer.isNotBlank()) answered++
        }
        val ms = (clock() - start).coerceAtLeast(1)
        val rates = format("%.1f ms each, %.0f requests/s, %.0f B/s", ms.toDouble() / requests, perSecond(requests, ms), perSecond(bytes, ms))
        return "small: $answered/$requests × ati in $ms ms: $rates"
    }

    /** The result of one bus monitor run. */
    internal data class Large(val text: String, val framesPerSecond: Double, val bufferFull: Boolean)

    private fun large(spaces: Boolean): Large {
        val name = if (spaces) "large (ats1, spaces)" else "large (ats0, no spaces)"
        // ids in the frames, no receive filter (the init may have set one)
        for (setup in listOf("ath1", if (spaces) "ats1" else "ats0", "atar", "atcf000", "atcm000")) command(setup)
        drain()
        transport.write("atma\r")
        val run = monitor()
        if (!run.stopped) {
            // any character stops the monitor
            transport.write("x")
            readUntilPrompt(STOP_TIMEOUT_MS)
        }
        if (run.frames == 0) return Large("$name: no frames in $monitorMs ms (no bus traffic: ignition on?) " + run.said.orEmpty(), 0.0, false)
        val seconds = run.ms / MS_PER_SECOND
        val rate = run.frames / seconds
        // the spaces are removed from each line: BUFFER FULL comes as BUFFERFULL
        val full = run.said?.contains("BUFFERFULL", ignoreCase = true) == true
        val end = when {
            full -> format("; BUFFER FULL after %.2f s and %d B (%d frames): the dongle cannot keep up", seconds, run.bytes, run.frames)
            run.said != null -> "; the dongle said " + run.said
            else -> "; no BUFFER FULL: the dongle keeps up with the bus"
        }
        val bytesPerFrame = run.bytes.toDouble() / run.frames
        val text = format(
            "%s: %d frames in %.2f s = %.0f frames/s, %.0f B/s, %.1f B/frame",
            name,
            run.frames,
            seconds,
            rate,
            run.bytes / seconds,
            bytesPerFrame,
        )
        return Large(text + end, rate, full)
    }

    /** What an `atma` delivered until [monitorMs] passed or the dongle stopped by itself (prompt). */
    private class MonitorRun(var frames: Int = 0, var bytes: Int = 0, var said: String? = null, var stopped: Boolean = false, var ms: Double = 0.0)

    private fun monitor(): MonitorRun {
        val run = MonitorRun()
        val line = StringBuilder()
        val start = clock()
        val end = start + monitorMs
        try {
            while (!run.stopped && clock() < end && transport.isConnected) {
                val ch = next() ?: continue
                run.bytes++
                if (ch == '\r' || ch == '\n' || ch == '>') {
                    addLine(run, line.toString().replace(" ", "").trim())
                    line.setLength(0)
                    run.stopped = ch == '>'
                } else if (ch.code != 0) {
                    line.append(ch)
                }
            }
        } catch (e: IOException) {
            run.said = "io: " + e.message
        }
        run.ms = (clock() - start).coerceAtLeast(1).toDouble()
        return run
    }

    private fun addLine(run: MonitorRun, text: String) {
        if (text.isEmpty() || text.equals("atma", ignoreCase = true)) return
        if (text.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) run.frames++ else run.said = text
    }

    /** The next character, or null after a short pause if none is there. */
    private fun next(): Char? {
        if (transport.available() > 0) {
            val data = transport.read()
            if (data != -1) return data.toChar()
        }
        Thread.sleep(1)
        return null
    }

    /** Sends [command] and returns its answer up to the prompt. */
    private fun command(command: String): String {
        transport.write(command + "\r")
        return readUntilPrompt(ANSWER_TIMEOUT_MS)
    }

    private fun readUntilPrompt(timeoutMs: Long): String {
        val answer = StringBuilder()
        val end = clock() + timeoutMs
        var prompt = false
        try {
            while (!prompt && clock() < end && transport.isConnected) {
                val ch = next()
                prompt = ch == '>'
                if (ch != null && !prompt) answer.append(ch)
            }
        } catch (e: IOException) {
            answer.append("io: ").append(e.message)
        }
        return answer.toString()
    }

    /** Throws away whatever is still coming in. */
    private fun drain() {
        readUntilPrompt(DRAIN_MS)
    }

    internal companion object {
        const val REQUESTS = 50
        const val MONITOR_MS = 5_000L
        private const val ANSWER_TIMEOUT_MS = 1_000L
        private const val STOP_TIMEOUT_MS = 500L
        private const val DRAIN_MS = 50L
        private const val MS_PER_SECOND = 1000.0

        /** Fewer frames than this share of those without spaces: the link is the limit. */
        private const val LINK_LIMITED = 0.85
        private const val PERCENT = 100

        private fun perSecond(count: Int, ms: Long): Double = count * MS_PER_SECOND / ms

        private fun format(pattern: String, vararg args: Any): String = String.format(Locale.ROOT, pattern, *args)

        /** What limits the dongle, if both runs saw frames and the one without spaces did not keep up. */
        internal fun verdict(withoutSpaces: Large, withSpaces: Large): String? {
            val share = withSpaces.framesPerSecond / withoutSpaces.framesPerSecond
            return when {
                withoutSpaces.framesPerSecond <= 0 || withSpaces.framesPerSecond <= 0 -> null
                !withoutSpaces.bufferFull && !withSpaces.bufferFull -> "verdict: the dongle keeps up with the whole bus"
                share < LINK_LIMITED -> format("verdict: with spaces only %.0f %% of the frames: the link (UART/Bluetooth) is the limit", share * PERCENT)
                else -> format("verdict: with spaces still %.0f %% of the frames: the dongle firmware is the limit, not the link", share * PERCENT)
            }
        }
    }
}
