package lu.fisch.canze.domain.expert

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

/** The bit positions as DDT4All counts them: the offset from the most significant bit. */
class ConfigBitsTest :
    ShouldSpec({
        should("read and write two bits two from the top (the GBA charge inhibition: mask 0x30)") {
            val bits = ConfigBits(byte = 2, offset = 2, count = 2)
            val record = listOf(0xff, 0x00, 0b1110_1111, 0x00, 0x00)

            bits.read(record) shouldBe 2
            bits.write(record, 1) shouldBe listOf(0xff, 0x00, 0b1101_1111, 0x00, 0x00)
        }

        should("read single bits from the top: Android Auto is 0x40 of the R-Link projection byte") {
            ConfigBits(0, 1, 1).read(listOf(0x40)) shouldBe 1
            ConfigBits(0, 0, 1).read(listOf(0x40)) shouldBe 0
            ConfigBits(0, 5, 1).write(listOf(0xc0), 1) shouldBe listOf(0xc4)
        }

        should("keep the value within its bits") {
            ConfigBits(0, 6, 2).write(listOf(0x00), 0xff) shouldBe listOf(0x03)
        }

        should("read and write values across bytes (a 16 bit counter)") {
            val bits = ConfigBits(byte = 1, offset = 0, count = 16)
            bits.read(listOf(0x00, 0x3a, 0x98, 0xff)) shouldBe 15_000
            bits.write(listOf(0x00, 0x00, 0x00, 0xff), 15_000) shouldBe listOf(0x00, 0x3a, 0x98, 0xff)
            ConfigBits(0, 7, 2).read(listOf(0x01, 0x80)) shouldBe 3
        }

        should("refuse bits it can't hold or a record too short") {
            shouldThrow<IllegalArgumentException> { ConfigBits(0, 8, 1) }
            shouldThrow<IllegalArgumentException> { ConfigBits(0, 0, 33) }
            shouldThrow<IllegalArgumentException> { ConfigBits(1, 0, 8).read(listOf(0x00)) }
        }
    })
