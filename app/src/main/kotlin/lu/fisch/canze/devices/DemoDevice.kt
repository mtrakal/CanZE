package lu.fisch.canze.devices

import java.util.Locale
import kotlin.math.roundToLong
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.domain.demo.DemoScenario
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger

/**
 * The dongle of the demo mode: no Bluetooth, no car. Every requested frame is answered with the
 * values of [DemoScenario] encoded into the frame's bits, so the fields, the screens, their plots
 * and Android Auto work as with a car. [onConnectionChange] reports the made-up connection (the
 * Bluetooth icon). The demo values are kept out of the history database and the logs by
 * `AppState.demoMode`, not here.
 */
class DemoDevice(
    logger: Logger = AppLog,
    private val onConnectionChange: (connected: Boolean) -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
) : Device(logger) {

    private val start = clock()

    @Volatile
    private var connected = false

    override fun usesBluetoothManager(): Boolean = false

    override val isConnected: Boolean
        get() = connected

    override fun connect(): Boolean {
        if (!connected) {
            connected = true
            onConnectionChange(true)
            initConnection()
        }
        return true
    }

    override fun disconnect() {
        connected = false
        stopAndJoin()
        onConnectionChange(false)
    }

    override fun requestFreeFrame(frame: Frame): Message = answer(frame)

    override fun requestIsoTpFrame(frame: Frame): Message = answer(frame)

    override fun initDevice(toughness: Int): Boolean = true

    override fun initDevice(toughness: Int, retries: Int): Boolean = true

    private fun answer(frame: Frame): Message {
        // a real dongle needs some ms per frame: do not spin the poller
        Thread.sleep(FRAME_MS)
        return Message(frame, encode(frame, clock() - start), false)
    }

    companion object {
        /** About what a frame costs on a real dongle. */
        private const val FRAME_MS = 25L

        private const val BITS_PER_BYTE = 8
        private const val UNAVAILABLE_FROM_BITS = 5
        private const val DEMO_TEXT = "DEMO"

        /** The data of [frame] (hex) whose fields decode to the demo values at [elapsedMs]. */
        fun encode(frame: Frame, elapsedMs: Long): String {
            val fields = frame.allFields
            val bits = fields.maxOfOrNull { it.getTo() + 1 } ?: BITS_PER_BYTE
            val bytes = (bits + BITS_PER_BYTE - 1) / BITS_PER_BYTE
            val data = CharArray(bytes * BITS_PER_BYTE) { '0' }
            for (field in fields) {
                val width = field.getTo() - field.getFrom() + 1
                if (width <= 0) continue
                fieldBits(field, width, elapsedMs).forEachIndexed { i, bit -> data[field.getFrom() + i] = bit }
            }
            return String(data).chunked(BITS_PER_BYTE).joinToString("") { String.format(Locale.ROOT, "%02x", it.toInt(2)) }
        }

        /** The [width] bits of [field]: its demo value as raw value (two's complement when signed), or text. */
        private fun fieldBits(field: Field, width: Int, elapsedMs: Long): String {
            if (field.isString || field.isHexString) {
                return DEMO_TEXT.map { it.code.toString(2).padStart(BITS_PER_BYTE, '0') }.joinToString("").padEnd(width, '0').take(width)
            }
            val raw = rawValue(field, width, elapsedMs)
            val modulus = 1L shl width
            var bits = java.lang.Long.toBinaryString(((raw % modulus) + modulus) % modulus).padStart(width, '0')
            // all ones means "not available" to the decoder
            if (width >= UNAVAILABLE_FROM_BITS && !bits.contains('0')) bits = bits.dropLast(1) + "0"
            return bits
        }

        /** The raw value of the demo value, in what [width] bits can hold. */
        private fun rawValue(field: Field, width: Int, elapsedMs: Long): Long {
            val max = if (field.isSigned) (1L shl (width - 1)) - 1 else (1L shl width) - 1
            val min = if (field.isSigned) -(1L shl (width - 1)) else 0L
            // a list (state) field: its second entry if it has one
            if (field.isList()) return minOf(1, field.listSize - 1).coerceAtLeast(0).toLong().coerceIn(min, max)
            val value = DemoScenario.value(field.sID, field.getUnit(), elapsedMs)
            val raw = if (value == null || field.resolution == 0.0) {
                // unknown: a small value of the field's range
                max / UNKNOWN_SHARE
            } else {
                (value / field.resolution + field.getOffset()).roundToLong()
            }
            return raw.coerceIn(min, max)
        }

        /** An unknown field gets 1/20 of its raw range. */
        private const val UNKNOWN_SHARE = 20
    }
}
