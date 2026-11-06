/*
    CanZE
    Take a closer look at your ZE car

    Copyright (C) 2015 - The CanZE Team
    http://canze.fisch.lu

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or any
    later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package lu.fisch.canze.devices.transport;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Android independent helpers for BLE "serial port" dongles: which GATT characteristics to use,
 * and how to split outgoing data into packets.
 *
 * BLE OBD dongles have no standard serial profile. Each vendor exposes a UART-like service with
 * one characteristic to notify on (dongle -> phone) and one to write to (phone -> dongle),
 * sometimes the same one. The well known layouts are tried first, then any service that has
 * both a notify and a write characteristic.
 */
public final class BleUart {

    // same values as BluetoothGattCharacteristic.PROPERTY_*
    public static final int PROPERTY_WRITE_NO_RESPONSE = 0x04;
    public static final int PROPERTY_WRITE = 0x08;
    public static final int PROPERTY_NOTIFY = 0x10;
    public static final int PROPERTY_INDICATE = 0x20;

    public static final UUID CLIENT_CHARACTERISTIC_CONFIG = shortUuid("2902");

    // {service, notify characteristic, write characteristic}
    private static final UUID[][] KNOWN_LAYOUTS = {
            // most Chinese clones, Veepeak, Konnwei
            {shortUuid("fff0"), shortUuid("fff1"), shortUuid("fff2")},
            // HM-10 style modules, one characteristic for both directions
            {shortUuid("ffe0"), shortUuid("ffe1"), shortUuid("ffe1")},
            // vLinker and others
            {shortUuid("18f0"), shortUuid("2af0"), shortUuid("2af1")},
            // Vgate iCar Pro BLE
            {UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2"),
                    UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f"),
                    UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f")},
    };

    // standard services that are never the data channel
    private static final UUID[] IGNORED_SERVICES = {
            shortUuid("1800"), // generic access
            shortUuid("1801"), // generic attribute
            shortUuid("180a"), // device information
            shortUuid("180f"), // battery
    };

    private BleUart() {
    }

    public static UUID shortUuid(String shortId) {
        return UUID.fromString("0000" + shortId + "-0000-1000-8000-00805f9b34fb");
    }

    /**
     * A characteristic as found during service discovery.
     */
    public static final class Characteristic {
        public final UUID service;
        public final UUID uuid;
        public final int properties;

        public Characteristic(UUID service, UUID uuid, int properties) {
            this.service = service;
            this.uuid = uuid;
            this.properties = properties;
        }

        boolean canNotify() {
            return (properties & (PROPERTY_NOTIFY | PROPERTY_INDICATE)) != 0;
        }

        boolean canWrite() {
            return (properties & (PROPERTY_WRITE | PROPERTY_WRITE_NO_RESPONSE)) != 0;
        }
    }

    /**
     * The pair of characteristics to use as the serial channel.
     */
    public static final class Channel {
        public final Characteristic notify;
        public final Characteristic write;

        Channel(Characteristic notify, Characteristic write) {
            this.notify = notify;
            this.write = write;
        }
    }

    /**
     * @return the channel to use, null if the device does not look like a BLE serial dongle
     */
    public static Channel pickChannel(List<Characteristic> characteristics) {
        for (UUID[] layout : KNOWN_LAYOUTS) {
            Characteristic notify = find(characteristics, layout[0], layout[1]);
            Characteristic write = find(characteristics, layout[0], layout[2]);
            if (notify != null && write != null && notify.canNotify() && write.canWrite())
                return new Channel(notify, write);
        }

        // unknown vendor: first service with a notify and a write characteristic. Prefer a single
        // characteristic doing both, as that is the most common unknown layout
        List<UUID> services = new ArrayList<>();
        for (Characteristic c : characteristics) {
            if (!services.contains(c.service) && !isIgnored(c.service)) services.add(c.service);
        }
        for (UUID service : services) {
            Characteristic notify = null;
            Characteristic write = null;
            for (Characteristic c : characteristics) {
                if (!c.service.equals(service)) continue;
                if (c.canNotify() && c.canWrite()) return new Channel(c, c);
                if (notify == null && c.canNotify()) notify = c;
                if (write == null && c.canWrite()) write = c;
            }
            if (notify != null && write != null) return new Channel(notify, write);
        }
        return null;
    }

    private static Characteristic find(List<Characteristic> characteristics, UUID service, UUID uuid) {
        for (Characteristic c : characteristics) {
            if (c.service.equals(service) && c.uuid.equals(uuid)) return c;
        }
        return null;
    }

    private static boolean isIgnored(UUID service) {
        for (UUID ignored : IGNORED_SERVICES) if (ignored.equals(service)) return true;
        return false;
    }

    /**
     * Split data in packets of at most packetSize bytes.
     */
    public static List<byte[]> chunk(byte[] data, int packetSize) {
        List<byte[]> packets = new ArrayList<>();
        int size = Math.max(1, packetSize);
        for (int start = 0; start < data.length; start += size) {
            int length = Math.min(size, data.length - start);
            byte[] packet = new byte[length];
            System.arraycopy(data, start, packet, 0, length);
            packets.add(packet);
        }
        return packets;
    }
}
