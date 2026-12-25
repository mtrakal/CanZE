package lu.fisch.canze.domain.elmtest

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

/** The dongle's hardware for the statistics: what the dongle tells about itself, never its address. */
class LinkIdentityTest :
    ShouldSpec({
        should("list what is known, and say so when nothing is") {
            LinkIdentity(services = listOf("FFF0"), manufacturer = "JINXUSOLU", model = "JXSL-MIC34LE").summary() shouldBe
                "services FFF0, maker JINXUSOLU, model JXSL-MIC34LE"
            LinkIdentity(usbVendorId = 0x1a86, usbProductId = 0x7523).summary() shouldBe "USB 1a86:7523"
            LinkIdentity().summary() shouldBe "nothing known"
        }

        should("shorten the Bluetooth base UUIDs only") {
            LinkIdentity.shortUuid("0000FFF0-0000-1000-8000-00805F9B34FB") shouldBe "FFF0"
            LinkIdentity.shortUuid("6e400001-b5a3-f393-e0a9-e50e24dcca9e") shouldBe "6e400001-b5a3-f393-e0a9-e50e24dcca9e"
        }
    })
