package lu.fisch.canze.domain.busrecord

import androidx.compose.runtime.Immutable
import lu.fisch.canze.domain.dump.DumpWriter

/** A block of 256 11 bit CAN ids ([first] to [last]), as an ELM327 filter (ATCF) and mask (ATCM). */
@Immutable
data class BusRange(val first: Int) {
    val last: Int get() = first + SIZE - 1
    val filter: String get() = "%03X".format(first)
    val mask: String get() = MASK

    companion object {
        const val SIZE = 0x100
        private const val MASK = "700"

        /** 000-0FF to 700-7FF: every 11 bit id. */
        val ALL: List<BusRange> = (0 until 8).map { BusRange(it * SIZE) }
    }
}

/** A frame the recorder heard: its id and data (hex). */
@Immutable
data class BusFrame(val timeMs: Long, val id: Int, val data: String)

/** The dongle as the bus recorder needs it. */
interface BusMonitorPort {
    fun stopPoller()

    fun startPoller()

    /** A connected ELM327: it can listen to the bus. */
    val canMonitor: Boolean

    /** Listens to [ranges] in turn, [dwellMs] each, until [running] turns false (blocks); see `ELM327.monitorBus`. */
    fun monitor(ranges: List<BusRange>, dwellMs: Long, running: () -> Boolean, onFrame: (String) -> Unit): String?
}

/** How a recording ended. */
sealed interface BusRecordResult {
    /** [file]: the recording; [problem]: what the dongle said that was not a frame, if anything. */
    data class Done(val file: String, val frames: Int, val problem: String?) : BusRecordResult

    data object NoDongle : BusRecordResult

    data object NoFile : BusRecordResult
}

/**
 * The bus recorder (debug builds): listens to blocks of CAN ids and writes every frame to
 * `bus-<date>.txt` (time in ms, id, data), with the marks the user sets ("now I switched the
 * lights") in between, to find the frame that carries a signal. It only listens: nothing is sent
 * on the bus. The poller is stopped while it records.
 */
class RecordBusUseCase(private val port: BusMonitorPort, private val file: DumpWriter, private val now: () -> Long = System::currentTimeMillis) {
    private val lock = Any()

    @Volatile
    private var open = false

    /** Records until [running] turns false (blocks); each frame also goes to [onFrame]. */
    fun record(ranges: List<BusRange>, dwellMs: Long, running: () -> Boolean, onFrame: (BusFrame) -> Unit): BusRecordResult {
        port.stopPoller()
        return try {
            when {
                !port.canMonitor -> BusRecordResult.NoDongle
                else -> file.open(FILE_NAME)?.let { recordTo(it, ranges, dwellMs, running, onFrame) } ?: BusRecordResult.NoFile
            }
        } finally {
            port.startPoller()
        }
    }

    private fun recordTo(name: String, ranges: List<BusRange>, dwellMs: Long, running: () -> Boolean, onFrame: (BusFrame) -> Unit): BusRecordResult {
        synchronized(lock) {
            open = true
            file.write(HEADER)
        }
        var frames = 0
        val problem = port.monitor(ranges, dwellMs, running) { line ->
            parse(line)?.let { frame ->
                frames++
                write("${frame.timeMs},${"%03X".format(frame.id)},${frame.data}")
                onFrame(frame)
            }
        }
        synchronized(lock) {
            open = false
            file.close()
        }
        return BusRecordResult.Done(name, frames, problem)
    }

    /** A mark in the recording: the user did something (switched the lights) now. */
    fun mark(number: Int) = write("${now()},$MARK,$number")

    private fun write(text: String) = synchronized(lock) { if (open) file.write(text) }

    /** "5D7FFFF00" → id 5D7, data FFFF00; null for anything shorter than an id and a byte. */
    private fun parse(line: String): BusFrame? = line.takeIf { it.length >= ID_DIGITS + 2 }
        ?.substring(0, ID_DIGITS)
        ?.toIntOrNull(HEX)
        ?.let { BusFrame(now(), it, line.substring(ID_DIGITS)) }

    private companion object {
        const val FILE_NAME = "bus"
        const val HEADER = "time_ms,id,data"
        const val MARK = "MARK"
        const val ID_DIGITS = 3
        const val HEX = 16
    }
}
