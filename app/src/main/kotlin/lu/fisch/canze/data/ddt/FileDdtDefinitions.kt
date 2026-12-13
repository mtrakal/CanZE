package lu.fisch.canze.data.ddt

import android.content.ContentResolver
import android.os.ParcelFileDescriptor
import androidx.core.net.toUri
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import lu.fisch.canze.domain.ddt.DdtArchiveEntry
import lu.fisch.canze.domain.ddt.DdtDefinitions
import lu.fisch.canze.domain.ddt.DdtEcu
import lu.fisch.canze.domain.ddt.DdtFile
import lu.fisch.canze.domain.ddt.EcuIdent

/**
 * The ECU definitions the user picks: a JSON file of DDT4All or its whole archive (`ecu.zip`), read
 * where it is. CanZE ships none of them, their licence does not allow it. [files] opens a location
 * (a content URI from the system file picker, see [contentFiles]) for random access.
 */
class FileDdtDefinitions(private val files: (String) -> FileChannel) : DdtDefinitions {
    override suspend fun open(location: String): Result<DdtFile> = catching {
        files(location).use { channel ->
            if (isZip(channel)) DdtFile.Archive(entries(ZipDirectory(channel))) else DdtFile.Ecu(DdtJsonParser.parse(text(channel)))
        }
    }

    override suspend fun openEntry(location: String, entry: String): Result<DdtEcu> = catching {
        files(location).use { channel ->
            val zip = ZipDirectory(channel)
            val file = requireNotNull(zip.entries[entry]) { "$entry is not in the archive" }
            DdtJsonParser.parse(zip.read(file, MAX_BYTES).decodeToString())
        }
    }

    private inline fun <T> catching(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (
        @Suppress("TooGenericExceptionCaught") e: Exception, // any problem of the user's file: I/O, permission, zip, JSON
    ) {
        Result.failure(e)
    }

    private fun isZip(channel: FileChannel): Boolean {
        if (channel.size() < Int.SIZE_BYTES) return false
        val head = ByteBuffer.allocate(Int.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        while (head.hasRemaining() && channel.read(head, head.position().toLong()) >= 0) Unit
        return !head.hasRemaining() && head.getInt(0) == ZIP_SIGNATURE
    }

    private fun text(channel: FileChannel): String {
        val size = channel.size()
        require(size > 0) { "the file is empty or can't be read here: copy it to the phone" }
        require(size <= MAX_BYTES) { "the file is larger than ${MAX_BYTES / MEGABYTE} MB" }
        val buffer = ByteBuffer.allocate(size.toInt())
        while (buffer.hasRemaining() && channel.read(buffer, buffer.position().toLong()) >= 0) Unit
        return String(buffer.array(), 0, buffer.position(), Charsets.UTF_8)
    }

    /** The ECU files of the archive (JSON in its root), named and grouped by its index if it has one. */
    private fun entries(zip: ZipDirectory): List<DdtArchiveEntry> {
        val files = zip.entries.keys.filter { it.lowercase(Locale.ROOT).endsWith(".json") && '/' !in it && it != INDEX }
        require(files.isNotEmpty()) { "no ECU files in the archive" }
        val index = zip.entries[INDEX]?.let { index(zip.read(it, MAX_BYTES).decodeToString()) }.orEmpty()
        return files.map { file ->
            index[file]?.let { entry ->
                DdtArchiveEntry(
                    file,
                    entry.ecuname.ifBlank { file.removeSuffix(".json") },
                    entry.group,
                    entry.projects,
                    entry.address,
                    entry.autoidents.map { EcuIdent(it.diagVersion, it.supplier, it.soft, it.version) },
                )
            } ?: DdtArchiveEntry(file)
        }.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    /** The index of DDT4All, empty if it can't be read: the ECU files are still there. */
    private fun index(text: String): Map<String, IndexEntry> = try {
        json.decodeFromString(MapSerializer(String.serializer(), IndexEntry.serializer()), text)
    } catch (_: IllegalArgumentException) {
        emptyMap()
    }

    @Serializable
    private data class IndexEntry(
        val ecuname: String = "",
        val group: String = "",
        val projects: List<String> = emptyList(),
        val address: String = "",
        val autoidents: List<IndexIdent> = emptyList(),
    )

    @Serializable
    private data class IndexIdent(
        @SerialName("diagnostic_version") val diagVersion: String = "",
        @SerialName("supplier_code") val supplier: String = "",
        @SerialName("soft_version") val soft: String = "",
        val version: String = "",
    )

    companion object {
        private const val MEGABYTE = 1 shl 20

        /** The largest DDT4All ECU files have about 11 MB, its index 13 MB. */
        private const val MAX_BYTES = 32 * MEGABYTE
        private const val ZIP_SIGNATURE = 0x04034b50
        private const val INDEX = "db.json"
        private val json = Json { ignoreUnknownKeys = true }

        /** Opens content URIs of [resolver]. */
        fun contentFiles(resolver: ContentResolver?): (String) -> FileChannel = { location ->
            val descriptor = requireNotNull(resolver?.openFileDescriptor(location.toUri(), "r")) { "can't open $location" }
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).channel
        }
    }
}
