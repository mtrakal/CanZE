package lu.fisch.canze.domain.ddt

import java.util.Locale
import kotlin.math.roundToLong

/** Reads and writes [DdtData] values in the bytes of a request or answer, as DDT4All does. */
object DdtCodec {
    private const val BYTE_MASK = 0xff
    private const val MAX_BITS = 63

    /** The value of [item] in [message] (bytes from the service byte on), null if the message is too short. */
    fun value(message: List<Int>, item: DdtItem, data: DdtData, ecuLittleEndian: Boolean = false): DdtValue? = if (data.ascii) {
        textRange(message, item, data)?.let { range -> DdtValue.Text(text(range.map { message[it] })) }
    } else {
        raw(message, item, data, ecuLittleEndian)?.let { decode(data, it) }
    }

    /** [message] with [value] written at [item], null if the message is too short or the value can't be coded. */
    fun putValue(message: List<Int>, item: DdtItem, data: DdtData, value: DdtValue, ecuLittleEndian: Boolean = false): List<Int>? {
        val range = textRange(message, item, data)
        return when {
            !data.ascii -> encode(data, value)?.let { put(message, item, data, it, ecuLittleEndian) }

            value !is DdtValue.Text || range == null -> null

            else -> message.toMutableList().also { bytes ->
                value.text.padEnd(data.bytes).take(data.bytes).forEachIndexed { i, char -> bytes[range.first + i] = char.code and BYTE_MASK }
            }
        }
    }

    /** The raw value of [item] in [message] (bytes from the service byte on), null if the message is too short. */
    fun raw(message: List<Int>, item: DdtItem, data: DdtData, ecuLittleEndian: Boolean = false): Long? {
        val bits = width(data)
        val window = window(message, item, bits) ?: return null
        return if (item.littleEndian ?: ecuLittleEndian) {
            reverseBytes((window.value shr item.bitOffset) and mask(bits), byteLength(bits))
        } else {
            (window.value shr (window.size * Byte.SIZE_BITS - item.bitOffset - bits)) and mask(bits)
        }
    }

    /** [message] with [raw] written at [item]; the other bits stay. Null if the message is too short. */
    fun put(message: List<Int>, item: DdtItem, data: DdtData, raw: Long, ecuLittleEndian: Boolean = false): List<Int>? {
        val bits = width(data)
        val window = window(message, item, bits) ?: return null
        val shift = if (item.littleEndian ?: ecuLittleEndian) item.bitOffset else window.size * Byte.SIZE_BITS - item.bitOffset - bits
        val value = if (item.littleEndian ?: ecuLittleEndian) reverseBytes(raw and mask(bits), byteLength(bits)) else raw and mask(bits)
        val changed = (window.value and (mask(bits) shl shift).inv()) or (value shl shift)
        return message.toMutableList().also { bytes ->
            for (i in 0 until window.size) {
                bytes[window.start + i] = ((changed shr ((window.size - 1 - i) * Byte.SIZE_BITS)) and BYTE_MASK.toLong()).toInt()
            }
        }
    }

    /** The value of [raw] as [data] codes it (numbers; text is read with [value]). */
    fun decode(data: DdtData, raw: Long): DdtValue {
        val bits = width(data)
        val number = if (data.signed && bits in 2..MAX_BITS && raw and (1L shl (bits - 1)) != 0L) raw - (1L shl bits) else raw
        return when {
            data.scaled -> DdtValue.Number((number * data.step + data.offset) / data.divideBy, data.unit)
            else -> data.list[number]?.let { DdtValue.Listed(number, it) } ?: DdtValue.Raw(number, hex(raw, byteLength(bits)))
        }
    }

    /** The raw value of [value] for [data], null if it can't be coded (text for a number, a list entry it doesn't have). */
    fun encode(data: DdtData, value: DdtValue): Long? {
        val raw = when (value) {
            is DdtValue.Number -> if (data.scaled) ((value.value * data.divideBy - data.offset) / data.step).roundToLong() else value.value.roundToLong()
            is DdtValue.Listed -> value.raw.takeIf { data.list[it] != null || data.list.isEmpty() }
            is DdtValue.Raw -> value.raw
            is DdtValue.Text -> null
        }
        return raw?.and(mask(width(data)))
    }

    /** Bits of [data]: text and values given in bytes only are whole bytes. */
    fun width(data: DdtData): Int = if (data.ascii) data.bytes * Byte.SIZE_BITS else data.bits

    private class Window(val start: Int, val size: Int, val value: Long)

    /** The bytes of a text at [item], null if [message] is too short. */
    private fun textRange(message: List<Int>, item: DdtItem, data: DdtData): IntRange? {
        val start = item.firstByte - 1
        return (start until start + data.bytes).takeIf { start >= 0 && it.last < message.size }
    }

    /** The bytes holding [bits] bits at [item], as one number. */
    private fun window(message: List<Int>, item: DdtItem, bits: Int): Window? {
        val start = item.firstByte - 1
        val size = byteLength(item.bitOffset + bits)
        val inMessage = start >= 0 && start + size <= message.size
        if (!inMessage || item.bitOffset + bits > MAX_BITS) return null
        var value = 0L
        for (i in 0 until size) value = (value shl Byte.SIZE_BITS) or (message[start + i] and BYTE_MASK).toLong()
        return Window(start, size, value)
    }

    private fun text(bytes: List<Int>): String = bytes.filter { it in PRINTABLE }.map { it.toChar() }.joinToString("").trim()

    private fun hex(raw: Long, bytes: Int): String = "%0${bytes * 2}X".format(Locale.ROOT, raw)

    private val PRINTABLE = 0x20..0x7e
}

private fun byteLength(bits: Int) = (bits + Byte.SIZE_BITS - 1) / Byte.SIZE_BITS

private fun mask(bits: Int): Long = if (bits >= Long.SIZE_BITS) -1L else (1L shl bits) - 1

private fun reverseBytes(value: Long, bytes: Int): Long {
    var result = 0L
    for (i in 0 until bytes) result = (result shl Byte.SIZE_BITS) or ((value shr (i * Byte.SIZE_BITS)) and 0xff.toLong())
    return result
}
