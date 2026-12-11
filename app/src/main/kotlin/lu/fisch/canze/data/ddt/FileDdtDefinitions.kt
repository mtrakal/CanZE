package lu.fisch.canze.data.ddt

import android.content.ContentResolver
import androidx.core.net.toUri
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.coroutines.cancellation.CancellationException
import lu.fisch.canze.domain.ddt.DdtDefinitions
import lu.fisch.canze.domain.ddt.DdtEcu

/**
 * The ECU definitions the user picks (a JSON file of DDT4All): CanZE ships none of them, their
 * licence does not allow it. [open] takes a content URI from the system file picker.
 */
class FileDdtDefinitions(private val resolver: ContentResolver?) : DdtDefinitions {
    override suspend fun open(location: String): Result<DdtEcu> = try {
        val stream = requireNotNull(resolver?.openInputStream(location.toUri())) { "can't open $location" }
        Result.success(DdtJsonParser.parse(stream.use(::text)))
    } catch (e: CancellationException) {
        throw e
    } catch (
        @Suppress("TooGenericExceptionCaught") e: Exception, // any problem of the user's file: I/O, permission, JSON
    ) {
        Result.failure(e)
    }

    private fun text(stream: InputStream): String {
        val bytes = stream.readAtMost(MAX_BYTES + 1)
        require(bytes.size <= MAX_BYTES) { "the file is larger than ${MAX_BYTES / MEGABYTE} MB" }
        return bytes.decodeToString()
    }

    private fun InputStream.readAtMost(limit: Int): ByteArray {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(CHUNK)
        while (buffer.size() < limit) {
            val read = read(chunk, 0, minOf(CHUNK, limit - buffer.size()))
            if (read < 0) break
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }

    private companion object {
        const val MEGABYTE = 1 shl 20

        /** The largest DDT4All ECU files have a few MB. */
        const val MAX_BYTES = 32 * MEGABYTE
        const val CHUNK = 64 * 1024
    }
}
