package lu.fisch.canze.data.elmtest

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.mockk.mockk
import java.io.File
import lu.fisch.canze.domain.logging.Logger

private const val BUS = """{"spaces":false,"frames":0,"bytes":0,"ms":0,"bufferFull":false}"""

/** Reports written before schema 3 kept the dongle's address: it is gone when they are read. */
class FileDongleReportsTest :
    ShouldSpec({
        should("drop the address of the dongle name and the old address fields of older reports") {
            val file = File.createTempFile("dongle_reports", ".json").apply { deleteOnExit() }
            file.writeText(
                """[{"timeMs":1,"info":{"appVersion":"0.0.8","car":128,"connection":"ELM327",""" +
                    """"dongleName":"Android-Vlink\n41:42:86:9A:BD:8F",""" +
                    """"phone":"Xiaomi","androidSdk":37},"speed":{"link":"BT","elmVersion":"ELM327 v2.3","description":"",""" +
                    """"small":{"requests":1,"answered":1,"ms":1,"bytes":1},"withoutSpaces":$BUS,"withSpaces":$BUS,"limit":null,""" +
                    """"hardware":{"macPrefix":"41:42:86","unitHash":"e86f70b4afef6bba"}},"schema":2}]""",
            )
            val reports = FileDongleReports(file, mockk<Logger>(relaxed = true))

            reports.list().single().info.dongleName shouldBe "Android-Vlink"

            reports.removeUpTo(0)
            file.readText() shouldNotContain "41:42:86"
            file.readText() shouldNotContain "unitHash"
        }
    })
