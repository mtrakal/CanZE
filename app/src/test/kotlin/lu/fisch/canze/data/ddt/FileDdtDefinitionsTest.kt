package lu.fisch.canze.data.ddt

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.result.shouldBeFailure
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import lu.fisch.canze.domain.ddt.DdtArchiveEntry
import lu.fisch.canze.domain.ddt.DdtFile
import lu.fisch.canze.domain.ddt.EcuIdent

/** Made-up ECU files, packed like the DDT4All archive (index `db.json` last, as there). */
class FileDdtDefinitionsTest :
    ShouldSpec({
        fun ecu(name: String) = """{"ecuname": "$name", "obd": {"send_id": "743", "recv_id": "763"}, "requests": [], "data": {}}"""

        val index = """
            {
              "TdB_test.json": {"address": "51", "group": "Tableau de bord", "protocol": "CAN", "projects": ["x10"], "ecuname": "TdB test", "autoidents": [{"diagnostic_version": "40", "supplier_code": "020", "soft_version": "0601", "version": "0A00", "x": 1}]},
              "ABS_test.json": {"address": "28", "group": "ABS", "protocol": "CAN", "projects": ["x52"], "ecuname": "ABS test", "autoidents": []}
            }
        """.trimIndent()

        fun entry(name: String, bytes: ByteArray, stored: Boolean) = ZipEntry(name).apply {
            if (stored) {
                method = ZipEntry.STORED
                size = bytes.size.toLong()
                crc = CRC32().apply { update(bytes) }.value
            }
        }

        fun zip(files: Map<String, String>, stored: Set<String> = emptySet()): File = File.createTempFile("ecu", ".zip").apply {
            deleteOnExit()
            ZipOutputStream(outputStream()).use { out ->
                for ((name, text) in files) {
                    val bytes = text.toByteArray()
                    out.putNextEntry(entry(name, bytes, name in stored))
                    out.write(bytes)
                    out.closeEntry()
                }
            }
        }

        fun definitions(file: File) = FileDdtDefinitions { FileChannel.open(file.toPath(), StandardOpenOption.READ) }

        val archive = zip(
            linkedMapOf(
                "graphics/abs.gif" to "GIF",
                "\$29/pki.json" to "{}",
                "TdB_test.json" to ecu("TdB_test"),
                "TdB_test.json.layout" to "{}",
                "ABS_test.json" to ecu("ABS_test"),
                "Other.json" to ecu("Other"),
                "db.json" to index,
            ),
            stored = setOf("ABS_test.json"),
        )

        should("list the ECU files of an archive with the names of its index") {
            val file = definitions(archive).open("ecu.zip").getOrThrow().shouldBeInstanceOf<DdtFile.Archive>()

            file.entries shouldBe listOf(
                DdtArchiveEntry("ABS_test.json", "ABS test", "ABS", listOf("x52"), "28"),
                DdtArchiveEntry("Other.json", "Other"),
                DdtArchiveEntry("TdB_test.json", "TdB test", "Tableau de bord", listOf("x10"), "51", listOf(EcuIdent("40", "020", "0601", "0A00"))),
            )
        }

        should("open deflated and stored entries of the archive") {
            definitions(archive).openEntry("ecu.zip", "TdB_test.json").getOrThrow().name shouldBe "TdB_test"
            definitions(archive).openEntry("ecu.zip", "ABS_test.json").getOrThrow().name shouldBe "ABS_test"
            definitions(archive).openEntry("ecu.zip", "Missing.json").shouldBeFailure()
        }

        should("list the files without an index") {
            val file = definitions(zip(mapOf("B.json" to ecu("B"), "A.json" to ecu("A")))).open("ecu.zip").getOrThrow()

            file shouldBe DdtFile.Archive(listOf(DdtArchiveEntry("A.json"), DdtArchiveEntry("B.json")))
        }

        should("open a single ECU file") {
            val json = File.createTempFile("ecu", ".json").apply {
                deleteOnExit()
                writeText(ecu("Single"))
            }

            val file = definitions(json).open("ecu.json").getOrThrow().shouldBeInstanceOf<DdtFile.Ecu>()

            file.ecu.name shouldBe "Single"
        }

        should("fail for an archive without ECU files and for a broken one") {
            definitions(zip(mapOf("readme.txt" to "hi"))).open("x.zip").shouldBeFailure()
            val broken = File.createTempFile("broken", ".zip").apply {
                deleteOnExit()
                writeBytes(archive.readBytes().copyOf(archive.length().toInt() - 10))
            }
            definitions(broken).open("x.zip").shouldBeFailure()
        }

        should("filter entries by words and by ZOE") {
            val tdb = DdtArchiveEntry("TdB_test.json", "TdB test", "Tableau de bord", listOf("x10Ph2"))

            tdb.zoe shouldBe true
            tdb.matches("tableau x10") shouldBe true
            tdb.matches("tableau x52") shouldBe false
            DdtArchiveEntry("A.json").zoe shouldBe false
        }
    })
