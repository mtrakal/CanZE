package lu.fisch.canze.data.ddt

import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.zip.Inflater

/**
 * Reads single files of a zip archive without going through all of it: the DDT4All archive has
 * hundreds of MB and its index is the last entry. Only what such archives use: stored or deflated
 * entries, no zip64, no encryption.
 */
internal class ZipDirectory(private val channel: FileChannel) {
    /** An entry: where its local header is, how it is packed. */
    data class Entry(val name: String, val method: Int, val compressedSize: Long, val size: Long, val offset: Long)

    /** The entries by name. */
    val entries: Map<String, Entry> = readDirectory()

    /** The bytes of [entry]; fails if it unpacks to more than [limit] bytes. */
    fun read(entry: Entry, limit: Int): ByteArray {
        require(entry.size <= limit) { "${entry.name} is larger than ${limit / MEGABYTE} MB" }
        val local = read(entry.offset, LOCAL_HEADER)
        require(local.getInt(0) == LOCAL_SIGNATURE) { "broken zip entry ${entry.name}" }
        val start = entry.offset + LOCAL_HEADER + local.u16(LOCAL_NAME_LENGTH) + local.u16(LOCAL_EXTRA_LENGTH)
        val packed = read(start, entry.compressedSize.toInt()).array()
        return when (entry.method) {
            STORED -> packed
            DEFLATED -> inflate(packed, entry)
            else -> throw IllegalArgumentException("${entry.name}: zip method ${entry.method} is not supported")
        }
    }

    private fun readDirectory(): Map<String, Entry> {
        val size = channel.size()
        val tailSize = minOf(size, (END_SIZE + MAX_COMMENT).toLong()).toInt()
        val tail = read(size - tailSize, tailSize)
        val end = requireNotNull((tailSize - END_SIZE downTo 0).firstOrNull { tail.getInt(it) == END_SIGNATURE }) { "no zip archive" }
        val count = tail.u16(end + END_COUNT)
        val offset = tail.u32(end + END_OFFSET)
        require(offset != ZIP64) { "zip64 archives are not supported" }
        val directory = read(offset, tail.u32(end + END_DIRECTORY_SIZE).toInt())
        var p = 0
        return buildMap {
            repeat(count) {
                require(directory.getInt(p) == DIRECTORY_SIGNATURE) { "broken zip directory" }
                val nameLength = directory.u16(p + NAME_LENGTH)
                val name = String(directory.array(), p + DIRECTORY_HEADER, nameLength, Charsets.UTF_8)
                put(
                    name,
                    Entry(name, directory.u16(p + METHOD), directory.u32(p + COMPRESSED), directory.u32(p + SIZE), directory.u32(p + LOCAL_OFFSET)),
                )
                p += DIRECTORY_HEADER + nameLength + directory.u16(p + EXTRA_LENGTH) + directory.u16(p + COMMENT_LENGTH)
            }
        }
    }

    private fun inflate(packed: ByteArray, entry: Entry): ByteArray {
        val out = ByteArray(entry.size.toInt())
        val inflater = Inflater(true)
        try {
            inflater.setInput(packed)
            var done = 0
            while (done < out.size && !inflater.finished()) {
                val n = inflater.inflate(out, done, out.size - done)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                done += n
            }
            require(done == out.size) { "broken zip entry ${entry.name}" }
        } finally {
            inflater.end()
        }
        return out
    }

    private fun read(position: Long, length: Int): ByteBuffer {
        val buffer = ByteBuffer.allocate(length).order(ByteOrder.LITTLE_ENDIAN)
        while (buffer.hasRemaining()) {
            if (channel.read(buffer, position + buffer.position()) < 0) throw EOFException("zip archive ends too early")
        }
        return buffer
    }

    private fun ByteBuffer.u16(index: Int): Int = getShort(index).toInt() and U16

    private fun ByteBuffer.u32(index: Int): Long = getInt(index).toLong() and U32

    private companion object {
        const val MEGABYTE = 1 shl 20
        const val U16 = 0xffff
        const val U32 = 0xffffffffL
        const val STORED = 0
        const val DEFLATED = 8
        const val ZIP64 = U32

        const val END_SIGNATURE = 0x06054b50
        const val END_SIZE = 22
        const val MAX_COMMENT = 0xffff
        const val END_COUNT = 10
        const val END_DIRECTORY_SIZE = 12
        const val END_OFFSET = 16

        const val DIRECTORY_SIGNATURE = 0x02014b50
        const val DIRECTORY_HEADER = 46
        const val METHOD = 10
        const val COMPRESSED = 20
        const val SIZE = 24
        const val NAME_LENGTH = 28
        const val EXTRA_LENGTH = 30
        const val COMMENT_LENGTH = 32
        const val LOCAL_OFFSET = 42

        const val LOCAL_SIGNATURE = 0x04034b50
        const val LOCAL_HEADER = 30
        const val LOCAL_NAME_LENGTH = 26
        const val LOCAL_EXTRA_LENGTH = 28
    }
}
