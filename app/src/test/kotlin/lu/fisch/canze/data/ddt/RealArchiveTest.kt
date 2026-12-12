package lu.fisch.canze.data.ddt

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import lu.fisch.canze.domain.ddt.DdtFile

/**
 * Reads the user's own DDT4All archive, which must stay outside the repository (licence):
 * `DDT_ARCHIVE=<path to ecu.zip> ./gradlew :app:testDebugUnitTest --tests '*RealArchiveTest'`.
 * Skipped without the variable.
 */
class RealArchiveTest :
    ShouldSpec({
        val path = System.getenv("DDT_ARCHIVE")

        should("list the archive and open the ZOE ECUs of it").config(enabled = path != null) {
            val file = File(checkNotNull(path))
            val definitions = FileDdtDefinitions { FileChannel.open(file.toPath(), StandardOpenOption.READ) }

            val started = System.nanoTime()
            val archive = definitions.open(file.path).getOrThrow().shouldBeInstanceOf<DdtFile.Archive>()
            val zoe = archive.entries.filter { it.zoe }
            println("${archive.entries.size} ECUs, ${zoe.size} of a ZOE, listed in ${(System.nanoTime() - started) / 1_000_000} ms")
            zoe.shouldNotBeEmpty()

            val failed = zoe.filter { definitions.openEntry(file.path, it.file).isFailure }.map { it.file }
            println("opened ${zoe.size - failed.size} of ${zoe.size}, failed: ${failed.take(10)}")
            failed shouldBe emptyList()
        }
    })
