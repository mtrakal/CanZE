package lu.fisch.canze.devices.transport;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public class BleUartTest {

    private static final int NOTIFY = BleUart.PROPERTY_NOTIFY;
    private static final int WRITE = BleUart.PROPERTY_WRITE;
    private static final int WRITE_NR = BleUart.PROPERTY_WRITE_NO_RESPONSE;

    private static BleUart.Characteristic c(String service, String uuid, int properties) {
        return new BleUart.Characteristic(BleUart.shortUuid(service), BleUart.shortUuid(uuid), properties);
    }

    @Test
    public void knownFff0Layout() {
        BleUart.Characteristic notify = c("fff0", "fff1", NOTIFY);
        BleUart.Characteristic write = c("fff0", "fff2", WRITE_NR);
        List<BleUart.Characteristic> list = Arrays.asList(c("180a", "2a29", 0x02), notify, write);

        BleUart.Channel channel = BleUart.pickChannel(list);

        assertSame(notify, channel.notify);
        assertSame(write, channel.write);
    }

    @Test
    public void singleCharacteristicForBothDirections() {
        BleUart.Characteristic both = c("ffe0", "ffe1", NOTIFY | WRITE_NR);

        BleUart.Channel channel = BleUart.pickChannel(Arrays.asList(both));

        assertSame(both, channel.notify);
        assertSame(both, channel.write);
    }

    @Test
    public void vgateIcarProLayout() {
        UUID service = UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2");
        UUID uuid = UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f");
        BleUart.Characteristic both = new BleUart.Characteristic(service, uuid, NOTIFY | WRITE | WRITE_NR);

        BleUart.Channel channel = BleUart.pickChannel(Arrays.asList(c("1801", "2a05", 0x20), both));

        assertSame(both, channel.notify);
    }

    @Test
    public void unknownVendorServiceIsFound() {
        BleUart.Characteristic notify = c("abcd", "abc1", NOTIFY);
        BleUart.Characteristic write = c("abcd", "abc2", WRITE);
        // generic attribute service has an indicate characteristic, it must be ignored
        List<BleUart.Characteristic> list = Arrays.asList(c("1801", "2a05", 0x20), notify, write);

        BleUart.Channel channel = BleUart.pickChannel(list);

        assertSame(notify, channel.notify);
        assertSame(write, channel.write);
    }

    @Test
    public void noSerialService() {
        assertNull(BleUart.pickChannel(Arrays.asList(c("180f", "2a19", NOTIFY), c("1800", "2a00", WRITE))));
    }

    @Test
    public void chunking() {
        List<byte[]> packets = BleUart.chunk("atfcsd300000\r".getBytes(), 5);

        assertEquals(3, packets.size());
        assertArrayEquals("atfcs".getBytes(), packets.get(0));
        assertArrayEquals("d3000".getBytes(), packets.get(1));
        assertArrayEquals("00\r".getBytes(), packets.get(2));
    }
}
