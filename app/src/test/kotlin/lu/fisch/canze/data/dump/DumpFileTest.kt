package lu.fisch.canze.data.dump

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import java.io.File
import java.util.Calendar
import lu.fisch.canze.domain.logging.NoOpLogger

class DumpFileTest :
    ShouldSpec({
        val date = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 7, 9, 5, 3) }.time

        should("write the lines to <folder><name>-<date>.txt") {
            val folder = tempdir().path + File.separator + "CanZE" + File.separator
            val dump = DumpFile({ true }, { folder }, NoOpLogger) { date }

            val path = dump.open("EVC")
            dump.write("first")
            dump.write("second")
            dump.close()

            path shouldBe folder + "EVC-2026-11-07-09-05-03.txt"
            File(folder + "EVC-2026-11-07-09-05-03.txt").readText() shouldBe "first" + System.lineSeparator() + "second" + System.lineSeparator()
        }

        should("not open a file when the storage is not writable, and ignore writes then") {
            val dump = DumpFile({ false }, { tempdir().path + File.separator }, NoOpLogger) { date }

            dump.open("EVC") shouldBe null
            dump.write("ignored")
            dump.close()
        }

        should("ignore writes after closing, as the old screens") {
            val folder = tempdir().path + File.separator
            val dump = DumpFile({ true }, { folder }, NoOpLogger) { date }
            dump.open("EVC")
            dump.close()

            dump.write("lost")

            File(folder + "EVC-2026-11-07-09-05-03.txt").readText() shouldBe ""
        }
    })
