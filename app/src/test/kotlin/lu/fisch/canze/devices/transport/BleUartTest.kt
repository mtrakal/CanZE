package lu.fisch.canze.devices.transport

import java.util.UUID
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class BleUartTest {
    @Test
    fun knownFff0Layout() {
        val notify = c("fff0", "fff1", NOTIFY)
        val write = c("fff0", "fff2", WRITE_NR)
        val list = listOf(c("180a", "2a29", 0x02), notify, write)

        val channel = BleUart.pickChannel(list)

        assertSame(notify, channel?.notify)
        assertSame(write, channel?.write)
    }

    @Test
    fun singleCharacteristicForBothDirections() {
        val both = c("ffe0", "ffe1", NOTIFY or WRITE_NR)

        val channel = BleUart.pickChannel(listOf(both))

        assertSame(both, channel?.notify)
        assertSame(both, channel?.write)
    }

    @Test
    fun vgateIcarProLayout() {
        val service = UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2")
        val uuid = UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f")
        val both = BleUart.Characteristic(service, uuid, NOTIFY or WRITE or WRITE_NR)

        val channel = BleUart.pickChannel(listOf(c("1801", "2a05", 0x20), both))

        assertSame(both, channel?.notify)
    }

    @Test
    fun unknownVendorServiceIsFound() {
        val notify = c("abcd", "abc1", NOTIFY)
        val write = c("abcd", "abc2", WRITE)
        // generic attribute service has an indicate characteristic, it must be ignored
        val list = listOf(c("1801", "2a05", 0x20), notify, write)

        val channel = BleUart.pickChannel(list)

        assertSame(notify, channel?.notify)
        assertSame(write, channel?.write)
    }

    @Test
    fun noSerialService() {
        assertNull(BleUart.pickChannel(listOf(c("180f", "2a19", NOTIFY), c("1800", "2a00", WRITE))))
    }

    @Test
    fun chunking() {
        val packets = BleUart.chunk("atfcsd300000\r".toByteArray(), 5)

        assertEquals(3, packets.size)
        assertArrayEquals("atfcs".toByteArray(), packets[0])
        assertArrayEquals("d3000".toByteArray(), packets[1])
        assertArrayEquals("00\r".toByteArray(), packets[2])
    }

    private companion object {
        const val NOTIFY = BleUart.PROPERTY_NOTIFY
        const val WRITE = BleUart.PROPERTY_WRITE
        const val WRITE_NR = BleUart.PROPERTY_WRITE_NO_RESPONSE

        fun c(service: String, uuid: String, properties: Int) =
            BleUart.Characteristic(requireNotNull(BleUart.shortUuid(service)), requireNotNull(BleUart.shortUuid(uuid)), properties)
    }
}
