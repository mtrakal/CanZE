package lu.fisch.canze.data.expert

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import java.io.File
import lu.fisch.canze.domain.expert.ExpertBackup
import lu.fisch.canze.domain.expert.ExpertFunctions

/** The backups survive a new instance (an app restart); a broken file counts as empty. */
class FileExpertBackupsTest :
    ShouldSpec({
        val function = ExpertFunctions.R_LINK_PROJECTION
        val backup = ExpertBackup("a", 1L, function.key, function.ecu, function.did, before = "24", after = "c4")

        should("keep the backups newest first in the file, also restored") {
            val file = File(tempdir(), "expert_backups.json")
            FileExpertBackups(file).apply {
                add(backup)
                add(backup.copy(id = "b", timeMs = 2L))
                markRestored("a")
            }

            FileExpertBackups(file).list() shouldBe listOf(backup.copy(id = "b", timeMs = 2L), backup.copy(restored = true))
        }

        should("read a broken file as empty") {
            val file = File(tempdir(), "expert_backups.json").apply { writeText("{not json") }

            FileExpertBackups(file).list().shouldBeEmpty()
        }
    })
