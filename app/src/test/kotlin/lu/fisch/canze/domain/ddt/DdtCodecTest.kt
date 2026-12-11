package lu.fisch.canze.domain.ddt

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.obd.Uds

/** The bit layout and value coding of DDT4All (`ecu_data.py`). */
class DdtCodecTest :
    ShouldSpec({
        fun bytes(hex: String) = requireNotNull(Uds.bytes(hex))

        context("big endian") {
            should("count the bit offset from the highest bit of the first byte") {
                // 62 6c 6f 00 00 30: bits 2..3 of byte 6 (mask 0x30) are 3
                DdtCodec.raw(bytes("626c6f000030"), DdtItem("x", 6, 2), DdtData("x", bits = 2)) shouldBe 3
                DdtCodec.raw(bytes("6201040fff"), DdtItem("x", 4, 4), DdtData("x", bits = 12)) shouldBe 0xfff
            }

            should("write only its bits") {
                DdtCodec.put(bytes("2e0122ff"), DdtItem("x", 4, 2), DdtData("x", bits = 2), 0) shouldBe bytes("2e0122cf")
                DdtCodec.put(bytes("2e01220000"), DdtItem("x", 4), DdtData("x", bits = 16), 0x3a98) shouldBe bytes("2e01223a98")
            }

            should("give null for a message too short or a start before it") {
                DdtCodec.raw(bytes("6202"), DdtItem("x", 3), DdtData("x")).shouldBeNull()
                DdtCodec.raw(bytes("6202"), DdtItem("x", 0), DdtData("x")).shouldBeNull()
            }
        }

        context("little endian") {
            should("shift from the lowest bit and swap the bytes") {
                // bytes 98 3a: 0x983a as one number, swapped 0x3a98
                DdtCodec.raw(bytes("6101983a"), DdtItem("x", 3), DdtData("x", bits = 16), ecuLittleEndian = true) shouldBe 0x3a98
                DdtCodec.raw(bytes("6101983a"), DdtItem("x", 3, littleEndian = false), DdtData("x", bits = 16), ecuLittleEndian = true) shouldBe 0x983a
            }

            should("write what it reads") {
                val data = DdtData("x", bits = 16)
                val item = DdtItem("x", 3, littleEndian = true)
                val written = requireNotNull(DdtCodec.put(bytes("31010000"), item, data, 0x1234))
                written shouldBe bytes("31013412")
                DdtCodec.raw(written, item, data) shouldBe 0x1234
            }
        }

        context("values") {
            should("scale as (raw * step + offset) / divideBy and back") {
                val data = DdtData("t", scaled = true, step = 0.5, offset = -40.0, divideBy = 2.0, unit = "°C")
                DdtCodec.decode(data, 100) shouldBe DdtValue.Number(5.0, "°C")
                DdtCodec.encode(data, DdtValue.Number(5.0)) shouldBe 100
            }

            should("read signed values as two's complement") {
                DdtCodec.decode(DdtData("s", bits = 8, scaled = true, signed = true), 0xfe) shouldBe DdtValue.Number(-2.0)
                DdtCodec.encode(DdtData("s", bits = 8, scaled = true, signed = true), DdtValue.Number(-2.0)) shouldBe 0xfe
            }

            should("show unscaled values as their list entry, else as hex") {
                val unit = DdtData("u", list = mapOf(0L to "Km", 16L to "Miles"))
                DdtCodec.decode(unit, 16) shouldBe DdtValue.Listed(16, "Miles")
                DdtCodec.decode(unit, 3) shouldBe DdtValue.Raw(3, "03")
                DdtCodec.encode(unit, DdtValue.Listed(16, "Miles")) shouldBe 16
                DdtCodec.encode(unit, DdtValue.Listed(5, "?")).shouldBeNull()
            }

            should("read and write text byte by byte, also longer than a number holds") {
                val vin = DdtData("vin", ascii = true, bytes = 17)
                val item = DdtItem("vin", 4)
                val answer = bytes("62f190") + "VF1AG000000000001".map { it.code }
                DdtCodec.value(answer, item, vin) shouldBe DdtValue.Text("VF1AG000000000001")
                DdtCodec.putValue(bytes("62f190") + List(17) { 0 }, item, vin, DdtValue.Text("ABC")) shouldBe
                    bytes("62f190") + "ABC".map { it.code } + List(14) { ' '.code }
            }

            should("not code text into a number") {
                DdtCodec.encode(DdtData("n", scaled = true), DdtValue.Text("12")).shouldBeNull()
            }
        }
    })
