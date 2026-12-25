package lu.fisch.canze.devices

import java.io.IOException
import java.util.Locale
import lu.fisch.canze.devices.transport.ElmTransport
import lu.fisch.canze.domain.elmtest.BusSpeed
import lu.fisch.canze.domain.elmtest.DongleSpeed
import lu.fisch.canze.domain.elmtest.SmallSpeed
import lu.fisch.canze.domain.elmtest.SpeedLimit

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
 * The caller initialises the dongle again afterwards. [run] reports the results as text and returns them
 * as a [DongleSpeed] (for the dongle statistics).
 */
class ElmSpeedTest(
    private val transport: ElmTransport,
    private val requests: Int = REQUESTS,
    private val monitorMs: Long = MONITOR_MS,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    fun run(report: (String) -> Unit): DongleSpeed {
        // the link really used (BLE, BT, WiFi, USB), not the one in the settings; never the address
        val link = transport.name.substringBefore(' ')
        report("link: $link\n")
        drain()
        val description = command("at@1").trim()
        // who makes it: an STN chip answers sti / stdi, a plain ELM327 or a clone says "?"
        val deviceId = command("at@2").trim()
        val stVersion = command("sti").trim()
        val stDevice = command("stdi").trim()
        val small = small()
        report("identity: ati=$elmVersion, at@1=$description, at@2=$deviceId, sti=$stVersion, stdi=$stDevice\n")
        report("hardware: " + transport.identity.summary() + "\n")
        report(text(small) + "\n")
        val withoutSpaces = large(spaces = false)
        report(text(withoutSpaces) + "\n")
        val withSpaces = large(spaces = true)
        report(text(withSpaces) + "\n")
        val limit = limit(withoutSpaces, withSpaces)
        verdict(limit, withoutSpaces, withSpaces)?.let { report(it + "\n") }
        return DongleSpeed(link, elmVersion, description, small, withoutSpaces, withSpaces, limit, deviceId, stVersion, stDevice, transport.identity)
    }

    /** The answer to `ati`: the ELM version the dongle claims. */
    private var elmVersion = ""

    private fun small(): SmallSpeed {
        drain()
        var bytes = 0
        var answered = 0
        val start = clock()
        repeat(requests) {
            val answer = command("ati")
            bytes += answer.length + "ati\r".length
            if (answer.isNotBlank()) {
                answered++
                if (elmVersion.isEmpty()) elmVersion = answer.trim()
            }
        }
        return SmallSpeed(requests, answered, (clock() - start).coerceAtLeast(1), bytes)
    }

    private fun large(spaces: Boolean): BusSpeed {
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
        // the spaces are removed from each line: BUFFER FULL comes as BUFFERFULL
        val full = run.said?.contains("BUFFERFULL", ignoreCase = true) == true
        return BusSpeed(spaces, run.frames, run.bytes, run.ms, full, run.said)
    }

    private fun text(small: SmallSpeed): String {
        val rates = format("%.1f ms each, %.0f requests/s, %.0f B/s", small.msPerRequest, small.requestsPerSecond, small.bytesPerSecond)
        return "small: ${small.answered}/${small.requests} × ati in ${small.ms} ms: $rates"
    }

    private fun text(bus: BusSpeed): String {
        val name = if (bus.spaces) "large (ats1, spaces)" else "large (ats0, no spaces)"
        if (bus.frames == 0) return "$name: no frames in $monitorMs ms (no bus traffic: ignition on?) " + bus.said.orEmpty()
        val seconds = bus.ms / MS_PER_SECOND
        val end = when {
            bus.bufferFull -> format("; BUFFER FULL after %.2f s and %d B (%d frames): the dongle cannot keep up", seconds, bus.bytes, bus.frames)
            bus.said != null -> "; the dongle said " + bus.said
            else -> "; no BUFFER FULL: the dongle keeps up with the bus"
        }
        val pattern = "%s: %d frames in %.2f s = %.0f frames/s, %.0f B/s, %.1f B/frame"
        return format(pattern, name, bus.frames, seconds, bus.framesPerSecond, bus.bytesPerSecond, bus.bytesPerFrame) + end
    }

    /** What an `atma` delivered until [monitorMs] passed or the dongle stopped by itself (prompt). */
    private class MonitorRun(var frames: Int = 0, var bytes: Int = 0, var said: String? = null, var stopped: Boolean = false, var ms: Long = 0)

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
        run.ms = (clock() - start).coerceAtLeast(1)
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

        private fun format(pattern: String, vararg args: Any): String = String.format(Locale.ROOT, pattern, *args)

        /** What limits the dongle, if both runs saw frames. */
        internal fun limit(withoutSpaces: BusSpeed, withSpaces: BusSpeed): SpeedLimit? = when {
            withoutSpaces.frames == 0 || withSpaces.frames == 0 -> null
            !withoutSpaces.bufferFull && !withSpaces.bufferFull -> SpeedLimit.KEEPS_UP
            share(withoutSpaces, withSpaces) < LINK_LIMITED -> SpeedLimit.LINK
            else -> SpeedLimit.FIRMWARE
        }

        private fun share(withoutSpaces: BusSpeed, withSpaces: BusSpeed): Double = withSpaces.framesPerSecond / withoutSpaces.framesPerSecond

        private fun verdict(limit: SpeedLimit?, withoutSpaces: BusSpeed, withSpaces: BusSpeed): String? {
            val percent = share(withoutSpaces, withSpaces) * PERCENT
            return when (limit) {
                null -> null
                SpeedLimit.KEEPS_UP -> "verdict: the dongle keeps up with the whole bus"
                SpeedLimit.LINK -> format("verdict: with spaces only %.0f %% of the frames: the link (UART/Bluetooth) is the limit", percent)
                SpeedLimit.FIRMWARE -> format("verdict: with spaces still %.0f %% of the frames: the dongle firmware is the limit, not the link", percent)
            }
        }
    }
}
