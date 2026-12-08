package lu.fisch.canze.actors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

class FrameTest {
    @Test
    fun freeFrame() {
        val frame = Frame(0x186, 100, null, null, null)

        assertFalse(frame.isIsoTp)
        assertFalse(frame.isExtended)
        assertEquals("186", frame.fromIdHex)
        assertEquals("186", frame.rID)
    }

    @Test
    fun isoTp11Bit() {
        val frame = Frame(0x7ec, 0, evc, "622002", null)

        assertTrue(frame.isIsoTp)
        assertFalse(frame.isExtended)
        assertEquals("7ec", frame.fromIdHex)
        assertEquals("7e4", frame.toIdHex)
        assertEquals("7e4", frame.toIdHexLSB)
        assertEquals("7ec.622002", frame.rID)
        // the request is the positive response with 0x40 removed from the service id
        assertEquals("222002", frame.requestId)
    }

    @Test
    fun isoTp29Bit() {
        val frame = Frame(0x18daf1db, 0, ph2Ecu, "62f190", null)

        assertTrue(frame.isIsoTp)
        assertTrue(frame.isExtended)
        assertEquals("18daf1db", frame.fromIdHex)
        assertEquals("18dadbf1", frame.toIdHex)
        // ELM ATSH takes the 24 low bits, ATCP the priority byte
        assertEquals("dadbf1", frame.toIdHexLSB)
        assertEquals("18", frame.toIdHexMSB)
        assertEquals("22f190", frame.requestId)
    }

    @Test
    fun vfcIsIsoTpButFfcIsNot() {
        assertTrue(Frame(0x800, 0, null, null, null).isIsoTp)
        assertFalse(Frame(0x801, 0, null, null, null).isIsoTp)
    }

    @Test
    fun ridIsLowerCase() {
        val frame = Frame(0x7ec, 0, evc, "62F190", null)

        assertEquals("7ec.62f190", frame.rID)
    }

    companion object {
        private lateinit var evc: Ecu
        private lateinit var ph2Ecu: Ecu

        @BeforeClass
        @JvmStatic
        fun setUpEcus() {
            evc = Ecu("EVC", 0, "E", 0x7ec, 0x7e4, "EVC", "", "", "", false)
            ph2Ecu = Ecu("BCM", 0, "E", 0x18daf1db, 0x18dadbf1, "BCM", "", "", "", true)
            Ecus.instance.add(evc)
            Ecus.instance.add(ph2Ecu)
        }
    }
}
