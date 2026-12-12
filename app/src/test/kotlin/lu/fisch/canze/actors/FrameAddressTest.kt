package lu.fisch.canze.actors

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

/** The request header of an ISO-TP frame (`atsh`), seen as `atsh000` for R-Link in a car log. */
class FrameAddressTest :
    ShouldSpec({
        should("send to the ECU the frame was made for when the car's table does not know it") {
            // 0x7f7 is in no car table: an ECU of a DDT definition
            val ecu = Ecu("DDT", 0, "", 0x7f7, 0x7f5, "DDT", "", "", "10C0", false)
            val frame = Frame(0x7f7, 0, ecu, "62f190", null)

            frame.toIdHex shouldBe "7f5"
            frame.toIdHexLSB shouldBe "7f5"
        }

        should("send to the ECU of the car's table for a frame without one") {
            val ecu = Ecu("Table", 0, "", 0x7f9, 0x7f8, "TBL", "", "", "10C0", false)
            Ecus.instance.add(ecu)

            Frame(0x7f9, 0, null, "62f190", null).toIdHex shouldBe "7f8"
        }
    })
