package lu.fisch.canze.domain.elmtest

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotContain

/** The dongle's hardware for the statistics: the maker of the module, never the address. */
class LinkIdentityTest :
    ShouldSpec({
        should("keep the maker's prefix and a hash of the address, not the address") {
            val identity = LinkIdentity.ofMac("00:1d:a5:12:34:56")

            identity.macPrefix shouldBe "00:1D:A5"
            identity.unitHash?.length shouldBe 16
            identity.unitHash.orEmpty() shouldNotContain "123456"
            identity.toString() shouldNotContain "12:34:56"
        }

        should("give the same hash for one dongle, with or without the BLE prefix, and another for another one") {
            LinkIdentity.ofMac("BLE:00:1D:A5:12:34:56") shouldBe LinkIdentity.ofMac("00:1D:A5:12:34:56")
            LinkIdentity.ofMac("00:1D:A5:12:34:57").unitHash shouldNotBe LinkIdentity.ofMac("00:1D:A5:12:34:56").unitHash
        }

        should("have no maker for a random address, nothing for no address") {
            val random = LinkIdentity.ofMac("C2:11:22:33:44:55")
            random.macPrefix shouldBe null
            random.unitHash shouldNotBe null

            LinkIdentity.ofMac(null) shouldBe LinkIdentity()
            LinkIdentity.ofMac("192.168.0.10:35000") shouldBe LinkIdentity()
        }

        should("shorten the Bluetooth base UUIDs only") {
            LinkIdentity.shortUuid("0000FFF0-0000-1000-8000-00805F9B34FB") shouldBe "FFF0"
            LinkIdentity.shortUuid("6e400001-b5a3-f393-e0a9-e50e24dcca9e") shouldBe "6e400001-b5a3-f393-e0a9-e50e24dcca9e"
        }
    })
