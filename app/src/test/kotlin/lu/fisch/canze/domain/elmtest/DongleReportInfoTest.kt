package lu.fisch.canze.domain.elmtest

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

/** The dongle name of a report is its Bluetooth name only, never its address. */
class DongleReportInfoTest :
    ShouldSpec({
        should("drop the address line the settings keep with the name") {
            DongleReportInfo.dongleNameOf("Android-Vlink\n41:42:86:9A:BD:8F") shouldBe "Android-Vlink"
            DongleReportInfo.dongleNameOf("IOS-Vlink (BLE)\n41:42:86:9A:BD:DA") shouldBe "IOS-Vlink (BLE)"
        }

        should("drop an address inside the name too") {
            DongleReportInfo.dongleNameOf("OBDII 00-1d-a5-12-34-56") shouldBe "OBDII"
        }

        should("give null when nothing is left") {
            DongleReportInfo.dongleNameOf(null) shouldBe null
            DongleReportInfo.dongleNameOf("41:42:86:9A:BD:8F") shouldBe null
            DongleReportInfo.dongleNameOf("") shouldBe null
        }
    })
