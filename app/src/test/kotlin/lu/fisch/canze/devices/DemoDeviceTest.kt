package lu.fisch.canze.devices

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.demo.DemoDrive
import lu.fisch.canze.domain.demo.DemoScenario
import lu.fisch.canze.domain.settings.FieldOptions

/** The demo answers decode, with the real decoder, to the values of [DemoScenario]. */
class DemoDeviceTest :
    ShouldSpec({
        fun field(frame: Frame, sid: String, from: Int, to: Int, resolution: Double, offset: Long, unit: String, options: Int = 0, list: String = "") =
            Field(sid, frame, from.toShort(), to.toShort(), resolution, 2, offset, unit, frame.responseId.orEmpty(), options.toShort(), "test", list)
                .also { frame.addField(it) }

        fun receive(frame: Frame, elapsedMs: Long) = Message(frame, DemoDevice.encode(frame, elapsedMs), false).onMessageCompleteEvent()

        should("encode a free frame field with resolution and offset") {
            val frame = Frame(0x5d7, 100, null, null, null)
            val speed = field(frame, Sid.RealSpeed, 0, 15, 0.01, 0, "km/h")

            receive(frame, 200_000)

            speed.getValue() shouldBe (DemoDrive.speed(200.0) plusOrMinus 0.01)
        }

        should("encode an ISO-TP field after the response bytes, also a signed negative one") {
            val frame = Frame(0x7ec, 0, null, "623204", null)
            val current = field(frame, Sid.TractionBatteryCurrent, 24, 39, 0.25, 32768, "A")

            receive(frame, 200_000)

            val expected = DemoScenario.value(Sid.TractionBatteryCurrent, "A", 200_000) ?: error("no current")
            current.getValue() shouldBe (expected plusOrMinus 0.25)
        }

        should("keep values the field cannot hold in its range and never send all ones") {
            val frame = Frame(0x186, 100, null, null, null)
            val small = field(frame, "186.0", 0, 7, 1.0, 0, "km/h")
            val signed = field(frame, "186.8", 8, 15, 1.0, 0, "", FieldOptions.FIELD_TYPE_SIGNED.toInt())

            receive(frame, 200_000)

            // about 100 km/h fits into 8 bits; an unknown signed field gets a small positive value
            small.getValue() shouldBe (DemoDrive.speed(200.0) plusOrMinus 1.0)
            signed.getValue() shouldBe 6.0
        }

        should("pick the second entry of a list field and a text for a string field") {
            val frame = Frame(0x35c, 100, null, null, null)
            val state = field(frame, Sid.VehicleState, 5, 7, 1.0, 0, "", list = "Sleeping;Driving;Charging")
            val text = field(frame, "35c.8", 8, 39, 1.0, 0, "", FieldOptions.FIELD_TYPE_STRING.toInt())

            receive(frame, 0)

            state.listValue shouldBe "Driving"
            text.stringValue shouldBe "DEMO"
        }

        should("not start an ISO-TP answer with 7f (a negative response)") {
            val frame = Frame(0x7bb, 0, null, "6103", null)
            field(frame, Sid.RealSoC, 192, 207, 0.01, 0, "%")

            DemoDevice.encode(frame, 0) shouldStartWith "00"
        }
    })
