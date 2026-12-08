package lu.fisch.canze.actors

import lu.fisch.canze.domain.settings.FieldOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Characterization tests: how a received Message is decoded into Field values. These pin the
 * current behaviour before the data layer is refactored.
 */
class FieldDecodingTest {
    @Test
    fun unsignedIsoTpValueWithResolution() {
        val frame = Frame(0x7ec, 0, null, "622002", null)
        // payload after the 3 response bytes: 0x0b2c = 2860
        val field = field(frame, 24, 39, 0.01, 0, 0)

        receive(frame, "6220020b2c")

        assertEquals(28.6, field.getValue(), DELTA)
    }

    @Test
    fun offsetIsSubtractedBeforeResolution() {
        val frame = Frame(0x186, 100, null, null, null)
        val field = field(frame, 0, 7, 1.0, 40, 0)

        receive(frame, "64")

        assertEquals(60.0, field.getValue(), DELTA)
    }

    @Test
    fun signedValue() {
        val frame = Frame(0x186, 100, null, null, null)
        val field = field(frame, 0, 7, 1.0, 0, FieldOptions.FIELD_TYPE_SIGNED.toInt())

        receive(frame, "f6")

        assertEquals(-10.0, field.getValue(), DELTA)
    }

    @Test
    fun bitsInTheMiddleOfAByte() {
        val frame = Frame(0x186, 100, null, null, null)
        // 0b1011_0100: bits 2..5 are 1101 = 13
        val field = field(frame, 2, 5, 1.0, 0, 0)

        receive(frame, "b4")

        assertEquals(13.0, field.getValue(), DELTA)
    }

    @Test
    fun allOnesMeansUnavailable() {
        val frame = Frame(0x186, 100, null, null, null)
        val field = field(frame, 0, 7, 1.0, 0, 0)

        receive(frame, "ff")

        assertTrue(field.getValue().isNaN())
    }

    @Test
    fun stringValue() {
        val frame = Frame(0x7ec, 0, null, "62f190", null)
        val field = field(frame, 24, 63, 1.0, 0, FieldOptions.FIELD_TYPE_STRING.toInt())

        receive(frame, "62f1905646314147") // "VF1AG"

        assertEquals("VF1AG", field.stringValue)
    }

    @Test
    fun tooShortMessageKeepsOldValue() {
        val frame = Frame(0x186, 100, null, null, null)
        val field = field(frame, 0, 15, 1.0, 0, 0)
        receive(frame, "0102")

        receive(frame, "01")

        assertEquals(0x0102.toDouble(), field.getValue(), DELTA)
    }

    @Test
    fun negativeResponseIsAnError() {
        val frame = Frame(0x7ec, 0, null, "622002", null)

        val message = Message(frame, "7f2212", false)

        assertTrue(message.isError)
        assertTrue(message.isError7f)
    }

    private companion object {
        const val DELTA = 1e-9

        fun field(frame: Frame, from: Int, to: Int, resolution: Double, offset: Long, options: Int): Field {
            val field = Field(
                "",
                frame,
                from.toShort(),
                to.toShort(),
                resolution,
                2,
                offset,
                "",
                frame.responseId.orEmpty(),
                options.toShort(),
                "test",
                "",
            )
            frame.addField(field)
            return field
        }

        fun receive(frame: Frame, data: String) {
            Message(frame, data, false).onMessageCompleteEvent()
        }
    }
}
