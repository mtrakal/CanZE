package lu.fisch.canze.actors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import lu.fisch.canze.activities.MainActivity;

/**
 * Characterization tests: how a received Message is decoded into Field values. These pin the
 * current behaviour before the data layer is refactored.
 */
public class FieldDecodingTest {

    private static final double DELTA = 1e-9;

    private static Field field(Frame frame, int from, int to, double resolution, long offset, int options) {
        Field field = new Field("", frame, (short) from, (short) to, resolution, 2, offset, "",
                frame.getResponseId() == null ? "" : frame.getResponseId(), (short) options, "test", "");
        frame.addField(field);
        return field;
    }

    private static void receive(Frame frame, String data) {
        new Message(frame, data, false).onMessageCompleteEvent();
    }

    @Test
    public void unsignedIsoTpValueWithResolution() {
        Frame frame = new Frame(0x7ec, 0, null, "622002", null);
        // payload after the 3 response bytes: 0x0b2c = 2860
        Field field = field(frame, 24, 39, 0.01, 0, 0);

        receive(frame, "6220020b2c");

        assertEquals(28.6, field.getValue(), DELTA);
    }

    @Test
    public void offsetIsSubtractedBeforeResolution() {
        Frame frame = new Frame(0x186, 100, null, null, null);
        Field field = field(frame, 0, 7, 1, 40, 0);

        receive(frame, "64");

        assertEquals(60, field.getValue(), DELTA);
    }

    @Test
    public void signedValue() {
        Frame frame = new Frame(0x186, 100, null, null, null);
        Field field = field(frame, 0, 7, 1, 0, MainActivity.FIELD_TYPE_SIGNED);

        receive(frame, "f6");

        assertEquals(-10, field.getValue(), DELTA);
    }

    @Test
    public void bitsInTheMiddleOfAByte() {
        Frame frame = new Frame(0x186, 100, null, null, null);
        // 0b1011_0100: bits 2..5 are 1101 = 13
        Field field = field(frame, 2, 5, 1, 0, 0);

        receive(frame, "b4");

        assertEquals(13, field.getValue(), DELTA);
    }

    @Test
    public void allOnesMeansUnavailable() {
        Frame frame = new Frame(0x186, 100, null, null, null);
        Field field = field(frame, 0, 7, 1, 0, 0);

        receive(frame, "ff");

        assertTrue(Double.isNaN(field.getValue()));
    }

    @Test
    public void stringValue() {
        Frame frame = new Frame(0x7ec, 0, null, "62f190", null);
        Field field = field(frame, 24, 63, 1, 0, MainActivity.FIELD_TYPE_STRING);

        receive(frame, "62f1905646314147"); // "VF1AG"

        assertEquals("VF1AG", field.getStringValue());
    }

    @Test
    public void tooShortMessageKeepsOldValue() {
        Frame frame = new Frame(0x186, 100, null, null, null);
        Field field = field(frame, 0, 15, 1, 0, 0);
        receive(frame, "0102");

        receive(frame, "01");

        assertEquals(0x0102, field.getValue(), DELTA);
    }

    @Test
    public void negativeResponseIsAnError() {
        Frame frame = new Frame(0x7ec, 0, null, "622002", null);

        Message message = new Message(frame, "7f2212", false);

        assertTrue(message.isError());
        assertTrue(message.isError7f());
    }
}
