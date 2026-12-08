package lu.fisch.canze.actors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

public class FrameTest {

    private static Ecu evc;
    private static Ecu ph2Ecu;

    @BeforeClass
    public static void setUpEcus() {
        evc = new Ecu("EVC", 0, "E", 0x7ec, 0x7e4, "EVC", "", "", "", false);
        ph2Ecu = new Ecu("BCM", 0, "E", 0x18daf1db, 0x18dadbf1, "BCM", "", "", "", true);
        Ecus.getInstance().add(evc);
        Ecus.getInstance().add(ph2Ecu);
    }

    @Test
    public void freeFrame() {
        Frame frame = new Frame(0x186, 100, null, null, null);

        assertFalse(frame.isIsoTp());
        assertFalse(frame.isExtended());
        assertEquals("186", frame.getFromIdHex());
        assertEquals("186", frame.getRID());
    }

    @Test
    public void isoTp11Bit() {
        Frame frame = new Frame(0x7ec, 0, evc, "622002", null);

        assertTrue(frame.isIsoTp());
        assertFalse(frame.isExtended());
        assertEquals("7ec", frame.getFromIdHex());
        assertEquals("7e4", frame.getToIdHex());
        assertEquals("7e4", frame.getToIdHexLSB());
        assertEquals("7ec.622002", frame.getRID());
        // the request is the positive response with 0x40 removed from the service id
        assertEquals("222002", frame.getRequestId());
    }

    @Test
    public void isoTp29Bit() {
        Frame frame = new Frame(0x18daf1db, 0, ph2Ecu, "62f190", null);

        assertTrue(frame.isIsoTp());
        assertTrue(frame.isExtended());
        assertEquals("18daf1db", frame.getFromIdHex());
        assertEquals("18dadbf1", frame.getToIdHex());
        // ELM ATSH takes the 24 low bits, ATCP the priority byte
        assertEquals("dadbf1", frame.getToIdHexLSB());
        assertEquals("18", frame.getToIdHexMSB());
        assertEquals("22f190", frame.getRequestId());
    }

    @Test
    public void vfcIsIsoTpButFfcIsNot() {
        assertTrue(new Frame(0x800, 0, null, null, null).isIsoTp());
        assertFalse(new Frame(0x801, 0, null, null, null).isIsoTp());
    }

    @Test
    public void ridIsLowerCase() {
        Frame frame = new Frame(0x7ec, 0, evc, "62F190", null);

        assertEquals("7ec.62f190", frame.getRID());
    }
}
