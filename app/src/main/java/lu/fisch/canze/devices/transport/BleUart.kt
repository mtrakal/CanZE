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
package lu.fisch.canze.devices.transport

import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * Android independent helpers for BLE "serial port" dongles: which GATT characteristics to use,
 * and how to split outgoing data into packets.
 * 
 * BLE OBD dongles have no standard serial profile. Each vendor exposes a UART-like service with
 * one characteristic to notify on (dongle -> phone) and one to write to (phone -> dongle),
 * sometimes the same one. The well known layouts are tried first, then any service that has
 * both a notify and a write characteristic.
 */
object BleUart {
    // same values as BluetoothGattCharacteristic.PROPERTY_*
    const val PROPERTY_WRITE_NO_RESPONSE: Int = 0x04
    const val PROPERTY_WRITE: Int = 0x08
    const val PROPERTY_NOTIFY: Int = 0x10
    const val PROPERTY_INDICATE: Int = 0x20

    val CLIENT_CHARACTERISTIC_CONFIG: UUID? = shortUuid("2902")

    // {service, notify characteristic, write characteristic}
    private val KNOWN_LAYOUTS = arrayOf<Array<UUID?>?>(
        // most Chinese clones, Veepeak, Konnwei
        arrayOf<UUID?>(shortUuid("fff0"), shortUuid("fff1"), shortUuid("fff2")),  // HM-10 style modules, one characteristic for both directions
        arrayOf<UUID?>(shortUuid("ffe0"), shortUuid("ffe1"), shortUuid("ffe1")),  // vLinker and others
        arrayOf<UUID?>(shortUuid("18f0"), shortUuid("2af0"), shortUuid("2af1")),  // Vgate iCar Pro BLE
        arrayOf<UUID?>(
            UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2"),
            UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f"),
            UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f")
        ),
    )

    // standard services that are never the data channel
    private val IGNORED_SERVICES = arrayOf<UUID>(
        shortUuid("1800")!!,  // generic access
        shortUuid("1801")!!,  // generic attribute
        shortUuid("180a")!!,  // device information
        shortUuid("180f")!!,  // battery
    )

    @JvmStatic
    fun shortUuid(shortId: String?): UUID? {
        return UUID.fromString("0000" + shortId + "-0000-1000-8000-00805f9b34fb")
    }

    /**
     * @return the channel to use, null if the device does not look like a BLE serial dongle
     */
    @JvmStatic
    fun pickChannel(characteristics: List<Characteristic>): Channel? {
        for (layout in KNOWN_LAYOUTS) {
            val notify = find(characteristics, layout!![0], layout[1])
            val write = find(characteristics, layout[0], layout[2])
            if (notify != null && write != null && notify.canNotify() && write.canWrite()) return Channel(notify, write)
        }

        // unknown vendor: first service with a notify and a write characteristic. Prefer a single
        // characteristic doing both, as that is the most common unknown layout
        val services: MutableList<UUID?> = ArrayList<UUID?>()
        for (c in characteristics) {
            if (!services.contains(c.service) && !isIgnored(c.service)) services.add(c.service)
        }
        for (service in services) {
            var notify: Characteristic? = null
            var write: Characteristic? = null
            for (c in characteristics) {
                if (c.service != service) continue
                if (c.canNotify() && c.canWrite()) return Channel(c, c)
                if (notify == null && c.canNotify()) notify = c
                if (write == null && c.canWrite()) write = c
            }
            if (notify != null && write != null) return Channel(notify, write)
        }
        return null
    }

    private fun find(characteristics: List<Characteristic>, service: UUID?, uuid: UUID?): Characteristic? {
        for (c in characteristics) {
            if (c.service == service && c.uuid == uuid) return c
        }
        return null
    }

    private fun isIgnored(service: UUID?): Boolean {
        for (ignored in IGNORED_SERVICES) if (ignored == service) return true
        return false
    }

    /**
     * Split data in packets of at most packetSize bytes.
     */
    @JvmStatic
    fun chunk(data: ByteArray, packetSize: Int): MutableList<ByteArray> {
        val packets: MutableList<ByteArray> = ArrayList()
        val size = max(1, packetSize)
        var start = 0
        while (start < data.size) {
            val length = min(size, data.size - start)
            val packet = ByteArray(length)
            System.arraycopy(data, start, packet, 0, length)
            packets.add(packet)
            start += size
        }
        return packets
    }

    /**
     * A characteristic as found during service discovery.
     */
    class Characteristic(val service: UUID, val uuid: UUID, val properties: Int) {
        fun canNotify(): Boolean {
            return (properties and (PROPERTY_NOTIFY or PROPERTY_INDICATE)) != 0
        }

        fun canWrite(): Boolean {
            return (properties and (PROPERTY_WRITE or PROPERTY_WRITE_NO_RESPONSE)) != 0
        }
    }

    /**
     * The pair of characteristics to use as the serial channel.
     */
    class Channel internal constructor(@JvmField val notify: Characteristic, @JvmField val write: Characteristic)
}
